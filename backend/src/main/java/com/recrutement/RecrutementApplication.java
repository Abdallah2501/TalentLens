package com.recrutement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class RecrutementApplication {
    public static void main(String[] args) {
        SpringApplication.run(RecrutementApplication.class, args);
    }
}
