package com.spars;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SparsBackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(SparsBackendApplication.class, args);
    }
}
