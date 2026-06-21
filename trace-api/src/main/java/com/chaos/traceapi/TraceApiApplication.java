package com.chaos.traceapi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = {"com.chaos.traceapi"})
@EnableFeignClients
public class TraceApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(TraceApiApplication.class, args);
    }
}
