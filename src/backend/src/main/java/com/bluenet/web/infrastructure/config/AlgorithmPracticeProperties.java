package com.bluenet.web.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "algorithm.practice")
public class AlgorithmPracticeProperties {
    private long runIntervalMs = 1000;
    private long submitIntervalMs = 2000;
    private long maxInflight = 2;
    private int maxSourceBytes = 64 * 1024;
    private int maxCustomInputBytes = 16 * 1024;
}
