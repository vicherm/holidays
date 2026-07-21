package com.example.holidays;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "holidays.runner.enabled=false")
class HolidaysApplicationTests {

    @Test
    void contextLoads() {
    }
}

