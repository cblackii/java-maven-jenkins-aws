package com.example.app;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApplicationTest {
    @Test
    void healthResponseReportsUp() {
        assertEquals("{\"status\":\"UP\"}\n", Application.healthResponse());
    }
}
