package com.spars.controller;

import com.spars.service.MlServiceClient;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLTransientConnectionException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@RestController
@RequestMapping("/api")
public class HealthController implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    /**
     * Bounded connection probe timeout (3s). Ensures health checks return well before
     * Docker Compose's 5-second health check timeout, avoiding false hung-container failures.
     */
    public static final long DEFAULT_PROBE_TIMEOUT_SECONDS = 3L;

    private final DataSource dataSource;
    private final MlServiceClient mlServiceClient;
    private final long probeTimeoutSeconds;
    private final ThreadPoolExecutor probeExecutor;

    @org.springframework.beans.factory.annotation.Autowired
    public HealthController(DataSource dataSource, MlServiceClient mlServiceClient) {
        this(dataSource, mlServiceClient, DEFAULT_PROBE_TIMEOUT_SECONDS);
    }

    public HealthController(DataSource dataSource, MlServiceClient mlServiceClient, long probeTimeoutSeconds) {
        this.dataSource = dataSource;
        this.mlServiceClient = mlServiceClient;
        this.probeTimeoutSeconds = probeTimeoutSeconds;
        // Strictly bounded thread pool: core=1, max=2, queue capacity=1.
        // Prevents task and thread accumulation under repeated timeouts or contention.
        this.probeExecutor = new ThreadPoolExecutor(
                1,
                2,
                30L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(1),
                new ThreadFactory() {
                    private final AtomicInteger count = new AtomicInteger(1);
                    @Override
                    public Thread newThread(Runnable r) {
                        Thread t = new Thread(r, "spars-health-probe-" + count.getAndIncrement());
                        t.setDaemon(true);
                        return t;
                    }
                },
                new ThreadPoolExecutor.AbortPolicy()
        );
        this.probeExecutor.allowCoreThreadTimeOut(true);
    }

    public int getActiveProbeThreads() {
        return probeExecutor.getActiveCount();
    }

    public int getProbePoolSize() {
        return probeExecutor.getPoolSize();
    }

    public boolean isProbeExecutorShutdown() {
        return probeExecutor.isShutdown();
    }

    @Override
    public void destroy() {
        probeExecutor.shutdown();
        try {
            if (!probeExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                probeExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            probeExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        Map<String, String> components = new LinkedHashMap<>();

        boolean dbUp = false;

        // If HikariCP is explicitly closed or stopped, database is immediately DOWN
        if (dataSource instanceof HikariDataSource hikari && (!hikari.isRunning() || hikari.isClosed())) {
            log.warn("Database health probe check failed: HikariDataSource is closed or not running");
            dbUp = false;
        } else if (probeExecutor.isShutdown()) {
            log.warn("Database health probe check failed: HealthController probe executor is shut down");
            dbUp = false;
        } else {
            Future<Boolean> future = null;
            try {
                future = probeExecutor.submit(() -> {
                    try (Connection conn = dataSource.getConnection()) {
                        if (Thread.currentThread().isInterrupted()) {
                            return false;
                        }
                        return conn.isValid(2);
                    }
                });

                Boolean valid = future.get(probeTimeoutSeconds, TimeUnit.SECONDS);
                dbUp = Boolean.TRUE.equals(valid);
                if (!dbUp) {
                    log.warn("Database health probe check failed: Connection validation returned false");
                }
            } catch (TimeoutException te) {
                if (future != null) {
                    future.cancel(true);
                }
                dbUp = false;
                if (dataSource instanceof HikariDataSource hikari && hikari.isRunning() && !hikari.isClosed()) {
                    HikariPoolMXBean mxBean = hikari.getHikariPoolMXBean();
                    if (mxBean != null) {
                        log.warn("Database health probe acquisition timed out after {}s under pool contention (active: {}, idle: {}, waiting: {}, total: {})",
                                probeTimeoutSeconds, mxBean.getActiveConnections(), mxBean.getIdleConnections(),
                                mxBean.getThreadsAwaitingConnection(), mxBean.getTotalConnections());
                    } else {
                        log.warn("Database health probe acquisition timed out after {}s", probeTimeoutSeconds);
                    }
                } else {
                    log.warn("Database health probe acquisition timed out after {}s", probeTimeoutSeconds);
                }
            } catch (ExecutionException ee) {
                Throwable cause = ee.getCause() != null ? ee.getCause() : ee;
                dbUp = false;
                if (dataSource instanceof HikariDataSource hikari && hikari.isRunning() && !hikari.isClosed()) {
                    HikariPoolMXBean mxBean = hikari.getHikariPoolMXBean();
                    if (cause instanceof SQLTransientConnectionException && mxBean != null && mxBean.getIdleConnections() == 0) {
                        log.warn("Database health probe connection acquisition failed due to pool contention (active: {}, idle: {}, waiting: {}): {}",
                                mxBean.getActiveConnections(), mxBean.getIdleConnections(),
                                mxBean.getThreadsAwaitingConnection(), cause.getMessage());
                    } else {
                        log.warn("Database health probe check failed (database unavailable): {}", cause.getMessage());
                    }
                } else {
                    log.warn("Database health probe check failed: {}", cause.getMessage());
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                if (future != null) {
                    future.cancel(true);
                }
                log.warn("Database health probe check was interrupted: {}", ie.getMessage());
                dbUp = false;
            } catch (RejectedExecutionException ree) {
                log.warn("Database health probe rejected: probe executor saturated or stopped ({})", ree.getMessage());
                dbUp = false;
            } catch (Exception e) {
                log.warn("Database health probe unexpected error: {}", e.getMessage());
                dbUp = false;
            }
        }
        components.put("database", dbUp ? "UP" : "DOWN");

        boolean mlUp = mlServiceClient.isServiceAvailable();
        components.put("mlService", mlUp ? "UP" : "UNAVAILABLE");

        boolean overallUp = dbUp;
        String status = overallUp ? "UP" : "DOWN";

        body.put("status", status);
        body.put("service", "spars-backend");
        body.put("timestamp", System.currentTimeMillis());
        body.put("components", components);

        if (!overallUp) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
        }

        return ResponseEntity.ok(body);
    }
}
