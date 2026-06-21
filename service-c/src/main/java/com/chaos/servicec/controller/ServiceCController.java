package com.chaos.servicec.controller;

import com.chaos.common.trace.TraceContext;
import com.chaos.servicec.entity.Order;
import com.chaos.servicec.entity.User;
import com.chaos.servicec.mapper.OrderMapper;
import com.chaos.servicec.mapper.UserMapper;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/c")
public class ServiceCController {

    private static final Logger log = LoggerFactory.getLogger(ServiceCController.class);

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private OrderMapper orderMapper;

    @GetMapping("/process")
    public ResponseEntity<Map<String, Object>> processGet(@RequestParam("data") String data) {
        log.info("Service C received GET request - data: {}, traceId: {}, color: {}",
                data, TraceContext.getTraceId(), TraceContext.getChaosColor());

        Map<String, Object> response = new HashMap<>();
        response.put("service", "service-c");
        response.put("traceId", TraceContext.getTraceId());
        response.put("chaosColor", TraceContext.getChaosColor());
        response.put("hop", TraceContext.get() != null ? TraceContext.get().getServiceHop() : 0);
        response.put("data", "Processed: " + data);
        response.put("timestamp", Instant.now().toString());

        return ResponseEntity.ok(response);
    }

    @PostMapping("/process")
    public ResponseEntity<Map<String, Object>> processPost(@RequestBody Map<String, Object> request) {
        log.info("Service C received POST request - traceId: {}, color: {}",
                TraceContext.getTraceId(), TraceContext.getChaosColor());

        Map<String, Object> response = new HashMap<>();
        response.put("service", "service-c");
        response.put("traceId", TraceContext.getTraceId());
        response.put("chaosColor", TraceContext.getChaosColor());
        response.put("hop", TraceContext.get() != null ? TraceContext.get().getServiceHop() : 0);
        response.put("received", request);
        response.put("timestamp", Instant.now().toString());

        return ResponseEntity.ok(response);
    }

    @PostMapping("/user/create")
    public ResponseEntity<Map<String, Object>> createUser(@RequestBody Map<String, Object> request) {
        log.info("Service C creating user - traceId: {}, color: {}",
                TraceContext.getTraceId(), TraceContext.getChaosColor());

        User user = new User();
        user.setUsername((String) request.get("username"));
        user.setEmail((String) request.get("email"));
        user.setAge(request.get("age") != null ? Integer.valueOf(request.get("age").toString()) : null);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());

        int result = userMapper.insert(user);

        Map<String, Object> response = new HashMap<>();
        response.put("service", "service-c");
        response.put("traceId", TraceContext.getTraceId());
        response.put("chaosColor", TraceContext.getChaosColor());
        response.put("action", "createUser");
        response.put("affectedRows", result);
        response.put("userId", user.getId());
        response.put("timestamp", Instant.now().toString());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/user/list")
    public ResponseEntity<Map<String, Object>> listUsers() {
        log.info("Service C listing users - traceId: {}, color: {}",
                TraceContext.getTraceId(), TraceContext.getChaosColor());

        List<User> users = userMapper.selectList(null);

        Map<String, Object> response = new HashMap<>();
        response.put("service", "service-c");
        response.put("traceId", TraceContext.getTraceId());
        response.put("chaosColor", TraceContext.getChaosColor());
        response.put("action", "listUsers");
        response.put("count", users.size());
        response.put("users", users);
        response.put("timestamp", Instant.now().toString());

        return ResponseEntity.ok(response);
    }

    @PostMapping("/order/create")
    public ResponseEntity<Map<String, Object>> createOrder(@RequestBody Map<String, Object> request) {
        log.info("Service C creating order - traceId: {}, color: {}",
                TraceContext.getTraceId(), TraceContext.getChaosColor());

        Order order = new Order();
        order.setUserId(request.get("userId") != null ? Long.valueOf(request.get("userId").toString()) : null);
        order.setProductName((String) request.get("productName"));
        order.setAmount(request.get("amount") != null ? new BigDecimal(request.get("amount").toString()) : BigDecimal.ZERO);
        order.setStatus("CREATED");
        order.setCreatedAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());

        int result = orderMapper.insert(order);

        Map<String, Object> response = new HashMap<>();
        response.put("service", "service-c");
        response.put("traceId", TraceContext.getTraceId());
        response.put("chaosColor", TraceContext.getChaosColor());
        response.put("action", "createOrder");
        response.put("affectedRows", result);
        response.put("orderId", order.getId());
        response.put("timestamp", Instant.now().toString());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/find/by-color")
    public ResponseEntity<Map<String, Object>> findByChaosColor(@RequestParam("color") String color) {
        log.info("Service C finding records by color: {}", color);

        List<User> users = userMapper.findByChaosColor(color);
        List<Order> orders = orderMapper.findByChaosColor(color);

        Map<String, Object> response = new HashMap<>();
        response.put("chaosColor", color);
        response.put("affectedUsers", users.size());
        response.put("affectedOrders", orders.size());
        response.put("users", users);
        response.put("orders", orders);
        response.put("timestamp", Instant.now().toString());

        return ResponseEntity.ok(response);
    }
}
