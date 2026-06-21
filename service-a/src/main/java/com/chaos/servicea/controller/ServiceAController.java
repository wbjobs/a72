package com.chaos.servicea.controller;

import com.chaos.common.trace.TraceContext;
import com.chaos.servicea.client.ServiceBClient;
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
@RequestMapping("/api/a")
public class ServiceAController {

    private static final Logger log = LoggerFactory.getLogger(ServiceAController.class);

    @Autowired
    private ServiceBClient serviceBClient;

    @GetMapping("/hello")
    public ResponseEntity<Map<String, Object>> hello() {
        Map<String, Object> response = new HashMap<>();
        response.put("service", "service-a");
        response.put("timestamp", Instant.now().toString());
        response.put("traceId", TraceContext.getTraceId());
        response.put("chaosColor", TraceContext.getChaosColor());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/process")
    public ResponseEntity<Map<String, Object>> processGet(@RequestParam("data") String data) {
        log.info("Service A received GET request - data: {}, traceId: {}, color: {}",
                data, TraceContext.getTraceId(), TraceContext.getChaosColor());

        long startTime = System.currentTimeMillis();
        try {
            Map<String, Object> bResponse = serviceBClient.processGet(data);

            long endTime = System.currentTimeMillis();
            TraceContext.recordServiceCall("service-b", startTime, endTime, true);

            Map<String, Object> response = new HashMap<>();
            response.put("service", "service-a");
            response.put("traceId", TraceContext.getTraceId());
            response.put("chaosColor", TraceContext.getChaosColor());
            response.put("hop", TraceContext.get() != null ? TraceContext.get().getServiceHop() : 0);
            response.put("serviceBResponse", bResponse);
            response.put("timestamp", Instant.now().toString());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            long endTime = System.currentTimeMillis();
            TraceContext.recordServiceCall("service-b", startTime, endTime, false);
            throw e;
        }
    }

    @PostMapping("/process")
    public ResponseEntity<Map<String, Object>> processPost(@RequestBody Map<String, Object> request) {
        log.info("Service A received POST request - traceId: {}, color: {}",
                TraceContext.getTraceId(), TraceContext.getChaosColor());

        long startTime = System.currentTimeMillis();
        try {
            Map<String, Object> bResponse = serviceBClient.processPost(request);

            long endTime = System.currentTimeMillis();
            TraceContext.recordServiceCall("service-b", startTime, endTime, true);

            Map<String, Object> response = new HashMap<>();
            response.put("service", "service-a");
            response.put("traceId", TraceContext.getTraceId());
            response.put("chaosColor", TraceContext.getChaosColor());
            response.put("hop", TraceContext.get() != null ? TraceContext.get().getServiceHop() : 0);
            response.put("serviceBResponse", bResponse);
            response.put("timestamp", Instant.now().toString());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            long endTime = System.currentTimeMillis();
            TraceContext.recordServiceCall("service-b", startTime, endTime, false);
            throw e;
        }
    }
}
