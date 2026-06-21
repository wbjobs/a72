package com.chaos.servicec.controller;

import com.chaos.servicec.service.TraceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/trace")
public class TraceQueryController {

    private static final Logger log = LoggerFactory.getLogger(TraceQueryController.class);

    @Autowired
    private TraceService traceService;

    @GetMapping("/by-trace-id")
    public ResponseEntity<Map<String, Object>> getByTraceId(@RequestParam("traceId") String traceId) {
        log.info("Querying trace by traceId: {}", traceId);
        return ResponseEntity.ok(traceService.getTraceByTraceId(traceId));
    }

    @GetMapping("/by-color")
    public ResponseEntity<Map<String, Object>> getByChaosColor(@RequestParam("color") String color) {
        log.info("Querying trace by chaos color: {}", color);
        return ResponseEntity.ok(traceService.getTraceByChaosColor(color));
    }
}
