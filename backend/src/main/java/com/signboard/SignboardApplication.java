package com.signboard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SignboardApplication {
    public static void main(String[] args) {
        SpringApplication.run(SignboardApplication.class, args);
    }
}
