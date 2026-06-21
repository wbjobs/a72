package com.chaos.serviceb.client;

import com.chaos.common.interceptor.FeignTraceInterceptor;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

@FeignClient(name = "service-c", url = "${service.c.url:http://localhost:8083}",
        configuration = FeignTraceInterceptor.class)
public interface ServiceCClient {

    @GetMapping("/api/c/process")
    Map<String, Object> processGet(@RequestParam("data") String data);

    @PostMapping("/api/c/process")
    Map<String, Object> processPost(@RequestBody Map<String, Object> request);

    @PostMapping("/api/c/user/create")
    Map<String, Object> createUser(@RequestBody Map<String, Object> user);

    @GetMapping("/api/c/user/list")
    Map<String, Object> listUsers();

    @PostMapping("/api/c/order/create")
    Map<String, Object> createOrder(@RequestBody Map<String, Object> order);
}
