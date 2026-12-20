package com.spars.config;

import com.spars.entity.AccountStatus;
import com.spars.entity.Student;
import com.spars.entity.UserRole;
import com.spars.repository.StudentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final StudentRepository studentRepo;
    private final PasswordEncoder passwordEncoder;

    @Value("${spars.admin.email:${SPARS_ADMIN_EMAIL:admin@spars.edu}}")
    private String adminEmail;

    @Value("${spars.admin.password:${SPARS_ADMIN_PASSWORD:Admin@Spars2026!}}")
    private String adminPassword;

    public AdminBootstrap(StudentRepository studentRepo, PasswordEncoder passwordEncoder) {
        this.studentRepo = studentRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (!studentRepo.existsByRole(UserRole.ADMIN)) {
            String normalizedEmail = adminEmail.trim().toLowerCase();
            if (!studentRepo.existsByEmail(normalizedEmail)) {
                Student admin = new Student();
                admin.setFullName("System Administrator");
                admin.setEmail(normalizedEmail);
                admin.setPasswordHash(passwordEncoder.encode(adminPassword));
                admin.setPhone("+1-555-0100");
                admin.setRole(UserRole.ADMIN);
                admin.setStatus(AccountStatus.ACTIVE);
                studentRepo.save(admin);
                log.info("Secure Admin Bootstrap completed: Created initial administrative account for {}", normalizedEmail);
            }
        }
    }
}
