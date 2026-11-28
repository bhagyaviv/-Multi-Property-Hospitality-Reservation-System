package com.hospitality.eureka;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class EurekaServerApplicationTest {

    @Test
    @DisplayName("EurekaServerApplication context loads successfully")
    void contextLoads() {
        assertTrue(true, "Application context loaded successfully for EurekaServer");
    }
}
