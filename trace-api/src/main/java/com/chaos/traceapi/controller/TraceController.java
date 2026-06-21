package com.chaos.traceapi.controller;

import com.chaos.traceapi.client.ServiceCClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/trace")
public class TraceController {

    private static final Logger log = LoggerFactory.getLogger(TraceController.class);

    @Autowired
    private ServiceCClient serviceCClient;

    @GetMapping("/by-trace-id/{traceId}")
    public ResponseEntity<Map<String, Object>> getByTraceId(@PathVariable("traceId") String traceId) {
        log.info("Querying trace by traceId: {}", traceId);

        Map<String, Object> traceData = serviceCClient.getTraceByTraceId(traceId);
        Map<String, Object> affectedRows = serviceCClient.findByChaosColor(
                traceData.get("originColor") != null ? traceData.get("originColor").toString() : "");

        Map<String, Object> response = new HashMap<>();
        response.put("traceId", traceId);
        response.put("queryTime", Instant.now().toString());
        response.put("callChain", traceData);
        response.put("affectedDatabaseRows", affectedRows);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/by-color/{color}")
    public ResponseEntity<Map<String, Object>> getByColor(@PathVariable("color") String color) {
        log.info("Querying trace by chaos color: {}", color);

        Map<String, Object> traceData = serviceCClient.getTraceByChaosColor(color);
        Map<String, Object> affectedRows = serviceCClient.findByChaosColor(color);

        Map<String, Object> response = new HashMap<>();
        response.put("chaosColor", color);
        response.put("queryTime", Instant.now().toString());
        response.put("callChain", traceData);
        response.put("affectedDatabaseRows", affectedRows);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/visualize/{color}")
    public ResponseEntity<Map<String, Object>> visualizeTrace(@PathVariable("color") String color) {
        log.info("Visualizing trace for color: {}", color);

        Map<String, Object> traceData = serviceCClient.getTraceByChaosColor(color);
        Map<String, Object> affectedRows = serviceCClient.findByChaosColor(color);

        Map<String, Object> response = new HashMap<>();
        response.put("chaosColor", color);
        response.put("queryTime", Instant.now().toString());

        if (traceData.get("servicePath") != null) {
            response.put("servicePathVisualization", String.join(" → ",
                    (Iterable<String>) traceData.get("servicePath")));
        }

        response.put("callChainSummary", buildSummary(traceData, affectedRows));
        response.put("callChain", traceData);
        response.put("affectedDatabaseRows", affectedRows);

        return ResponseEntity.ok(response);
    }

    private Map<String, Object> buildSummary(Map<String, Object> traceData, Map<String, Object> affectedRows) {
        Map<String, Object> summary = new HashMap<>();

        int totalHops = traceData.get("totalHops") != null ?
                Integer.parseInt(traceData.get("totalHops").toString()) : 0;
        int affectedUsers = affectedRows.get("affectedUsers") != null ?
                Integer.parseInt(affectedRows.get("affectedUsers").toString()) : 0;
        int affectedOrders = affectedRows.get("affectedOrders") != null ?
                Integer.parseInt(affectedRows.get("affectedOrders").toString()) : 0;

        summary.put("totalServiceHops", totalHops);
        summary.put("servicesVisited", traceData.get("servicePath"));
        summary.put("totalAffectedRows", affectedUsers + affectedOrders);
        summary.put("affectedUsers", affectedUsers);
        summary.put("affectedOrders", affectedOrders);

        return summary;
    }
}
