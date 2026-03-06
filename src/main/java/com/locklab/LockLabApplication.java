package com.locklab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@EnableJpaAuditing
@SpringBootApplication
public class LockLabApplication {

    public static void main(String[] args) {
        SpringApplication.run(LockLabApplication.class, args);
    }
}
