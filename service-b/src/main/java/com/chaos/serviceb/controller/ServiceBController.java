package com.chaos.serviceb.controller;

import com.chaos.common.trace.TraceContext;
import com.chaos.serviceb.client.ServiceCClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/b")
public class ServiceBController {

    private static final Logger log = LoggerFactory.getLogger(ServiceBController.class);

    @Autowired
    private ServiceCClient serviceCClient;

    @GetMapping("/process")
    public ResponseEntity<Map<String, Object>> processGet(@RequestParam("data") String data) {
        log.info("Service B received GET request - data: {}, traceId: {}, color: {}",
                data, TraceContext.getTraceId(), TraceContext.getChaosColor());

        long startTime = System.currentTimeMillis();
        try {
            Map<String, Object> cResponse = serviceCClient.processGet(data);

            long endTime = System.currentTimeMillis();
            TraceContext.recordServiceCall("service-c", startTime, endTime, true);

            Map<String, Object> response = new HashMap<>();
            response.put("service", "service-b");
            response.put("traceId", TraceContext.getTraceId());
            response.put("chaosColor", TraceContext.getChaosColor());
            response.put("hop", TraceContext.get() != null ? TraceContext.get().getServiceHop() : 0);
            response.put("serviceCResponse", cResponse);
            response.put("timestamp", Instant.now().toString());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            long endTime = System.currentTimeMillis();
            TraceContext.recordServiceCall("service-c", startTime, endTime, false);
            throw e;
        }
    }

    @PostMapping("/process")
    public ResponseEntity<Map<String, Object>> processPost(@RequestBody Map<String, Object> request) {
        log.info("Service B received POST request - traceId: {}, color: {}",
                TraceContext.getTraceId(), TraceContext.getChaosColor());

        long startTime = System.currentTimeMillis();
        try {
            String action = (String) request.getOrDefault("action", "default");
            Map<String, Object> cResponse;

            if ("createUser".equals(action)) {
                cResponse = serviceCClient.createUser(request);
            } else if ("createOrder".equals(action)) {
                cResponse = serviceCClient.createOrder(request);
            } else if ("listUsers".equals(action)) {
                cResponse = serviceCClient.listUsers();
            } else {
                cResponse = serviceCClient.processPost(request);
            }

            long endTime = System.currentTimeMillis();
            TraceContext.recordServiceCall("service-c", startTime, endTime, true);

            Map<String, Object> response = new HashMap<>();
            response.put("service", "service-b");
            response.put("traceId", TraceContext.getTraceId());
            response.put("chaosColor", TraceContext.getChaosColor());
            response.put("hop", TraceContext.get() != null ? TraceContext.get().getServiceHop() : 0);
            response.put("serviceCResponse", cResponse);
            response.put("timestamp", Instant.now().toString());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            long endTime = System.currentTimeMillis();
            TraceContext.recordServiceCall("service-c", startTime, endTime, false);
            throw e;
        }
    }
}
