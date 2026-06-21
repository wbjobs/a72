package com.chaos.traceapi.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

@FeignClient(name = "service-c", url = "${service.c.url:http://localhost:8083}")
public interface ServiceCClient {

    @GetMapping("/api/c/find/by-color")
    Map<String, Object> findByChaosColor(@RequestParam("color") String color);

    @GetMapping("/api/trace/by-trace-id")
    Map<String, Object> getTraceByTraceId(@RequestParam("traceId") String traceId);

    @GetMapping("/api/trace/by-color")
    Map<String, Object> getTraceByChaosColor(@RequestParam("color") String color);
}
