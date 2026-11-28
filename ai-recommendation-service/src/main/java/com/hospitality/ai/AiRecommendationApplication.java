package com.hospitality.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class AiRecommendationApplication {
    public static void main(String[] args) {
        SpringApplication.run(AiRecommendationApplication.class, args);
    }
}
