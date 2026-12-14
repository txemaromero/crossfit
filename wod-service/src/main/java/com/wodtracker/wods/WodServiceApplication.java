package com.wodtracker.wods;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class WodServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(WodServiceApplication.class, args);
    }
}
