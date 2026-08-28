package com.example.metame_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MetaMeBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(MetaMeBackendApplication.class, args);
    }

}
