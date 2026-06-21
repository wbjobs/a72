package com.chaos.serviceb.aspect;

import com.chaos.common.trace.TraceContext;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Aspect
@Component
public class FaultInjectionAspect {

    private static final Logger log = LoggerFactory.getLogger(FaultInjectionAspect.class);
    private static final String SERVICE_NAME = "service-b";

    @Around("execution(* com.chaos.serviceb.controller..*.*(..))")
    public Object injectFault(ProceedingJoinPoint joinPoint) throws Throwable {
        TraceContext.FaultInstruction fault = TraceContext.getFaultInstruction();

        if (fault == null || !fault.shouldTriggerForService(SERVICE_NAME)) {
            return joinPoint.proceed();
        }

        log.info("Fault injection triggered for service-b - type: {}, traceId: {}, color: {}",
                fault.getFaultType(), TraceContext.getTraceId(), TraceContext.getChaosColor());
        TraceContext.addLogSnippet("INFO", SERVICE_NAME,
                "Fault injection triggered: type=" + fault.getFaultType());

        switch (fault.getFaultType()) {
            case DELAY:
                return handleDelay(joinPoint, fault);
            case EXCEPTION:
                return handleException(fault);
            case EMPTY_RESPONSE:
                return handleEmptyResponse();
            default:
                return joinPoint.proceed();
        }
    }

    private Object handleDelay(ProceedingJoinPoint joinPoint, TraceContext.FaultInstruction fault) throws Throwable {
        long delayMs = fault.getDelayMs();
        log.info("Injecting delay of {}ms in service-b", delayMs);
        TraceContext.addLogSnippet("INFO", SERVICE_NAME, "Injecting delay: " + delayMs + "ms");
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            TraceContext.addLogSnippet("WARN", SERVICE_NAME, "Delay interrupted");
        }
        return joinPoint.proceed();
    }

    private Object handleException(TraceContext.FaultInstruction fault) throws Throwable {
        String exClass = fault.getExceptionClass();
        String exMsg = fault.getExceptionMessage();
        log.info("Injecting exception in service-b - class: {}, message: {}", exClass, exMsg);
        TraceContext.addLogSnippet("ERROR", SERVICE_NAME,
                "Injecting exception: " + exClass + " - " + exMsg);

        if (exClass != null) {
            try {
                Class<?> clazz = Class.forName(exClass);
                if (Throwable.class.isAssignableFrom(clazz)) {
                    Throwable throwable;
                    if (exMsg != null) {
                        throwable = (Throwable) clazz.getConstructor(String.class).newInstance(exMsg);
                    } else {
                        throwable = (Throwable) clazz.getDeclaredConstructor().newInstance();
                    }
                    throw throwable;
                }
            } catch (ClassNotFoundException e) {
                log.warn("Exception class not found: {}, using RuntimeException instead", exClass);
            } catch (Exception e) {
                log.warn("Failed to instantiate exception class: {}, using RuntimeException instead", exClass, e);
            }
        }
        throw new RuntimeException(exMsg != null ? exMsg : "Chaos injected fault exception");
    }

    private Object handleEmptyResponse() {
        log.info("Injecting empty response in service-b");
        TraceContext.addLogSnippet("INFO", SERVICE_NAME, "Injecting empty response");

        Map<String, Object> emptyBody = new HashMap<>();
        emptyBody.put("service", SERVICE_NAME);
        emptyBody.put("traceId", TraceContext.getTraceId());
        emptyBody.put("chaosColor", TraceContext.getChaosColor());
        emptyBody.put("empty", true);
        emptyBody.put("data", Collections.emptyMap());
        return ResponseEntity.ok(emptyBody);
    }
}
