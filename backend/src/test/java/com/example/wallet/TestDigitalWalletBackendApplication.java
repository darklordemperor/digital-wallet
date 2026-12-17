package com.example.wallet;

import org.springframework.boot.SpringApplication;

public class TestDigitalWalletBackendApplication {

    public static void main(String[] args) {
        SpringApplication.from(DigitalWalletBackendApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
