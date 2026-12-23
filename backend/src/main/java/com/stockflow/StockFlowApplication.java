package com.stockflow;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class StockFlowApplication {

    public static void main(String[] args) {
        // Ensure consistent UTC timezone across JVM, JDBC driver, and PostgreSQL sessions.
        // Avoids failures with legacy OS timezone aliases (e.g., Asia/Calcutta on PostgreSQL 18).
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(StockFlowApplication.class, args);
    }
}
