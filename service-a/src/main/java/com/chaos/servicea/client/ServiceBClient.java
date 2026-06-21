package com.chaos.servicea.client;

import com.chaos.common.interceptor.FeignTraceInterceptor;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

@FeignClient(name = "service-b", url = "${service.b.url:http://localhost:8082}",
        configuration = FeignTraceInterceptor.class)
public interface ServiceBClient {

    @GetMapping("/api/b/process")
    Map<String, Object> processGet(@RequestParam("data") String data);

    @PostMapping("/api/b/process")
    Map<String, Object> processPost(@RequestBody Map<String, Object> request);
}
