package com.instakill.api.rest;


import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    @GetMapping
    public Map<String, Object> health() {

        String hostname = System.getenv("INSTANCE_NAME");

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("hostname", hostname);
        response.put("status", "UP");

        return response;
    }
}
