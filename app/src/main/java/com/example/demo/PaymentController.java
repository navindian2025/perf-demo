package com.example.demo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class PaymentController {

    private final JdbcTemplate jdbc;

    public PaymentController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Example endpoint: /pay?id=1
     * It performs a blocking SELECT (borrows a connection) and then sleeps a bit
     * so the thread and connection stay occupied.
     */
    @GetMapping("/pay")
    public Map<String, Object> pay(@RequestParam(defaultValue = "1") int id) throws InterruptedException {
        Map<String, Object> row = jdbc.queryForMap("SELECT id, amount, status FROM payments WHERE id = ?", id);
        // Simulate processing/DB wait to keep thread and connection occupied.
        Thread.sleep(150); // we can try with different values
        return row;
    }
}
