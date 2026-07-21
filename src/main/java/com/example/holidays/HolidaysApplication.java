package com.example.holidays;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class HolidaysApplication {

    public static void main(String[] args) {
        SpringApplication.run(HolidaysApplication.class, args);
    }
}

