package com.example.holidays.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "holidays")
public record ReconciliationProperties(String sourceDir, String forecastFileName, String reportFileName) {
}

