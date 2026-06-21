package com.chaos.common.filter;

import com.chaos.common.trace.ColorGenerator;
import com.chaos.common.trace.TraceContext;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(TraceFilter.class);

    @Value("${spring.application.name:unknown-service}")
    private String serviceName;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;

        try {
            String traceId = httpRequest.getHeader(TraceContext.HEADER_TRACE_ID);

            TraceContext.TraceData traceData = null;

            if (traceId != null && !traceId.isEmpty()) {
                traceData = TraceContext.loadFromStore(traceId);
                if (traceData != null) {
                    log.debug("Loaded trace context from store - traceId: {}, color: {}, hop: {}",
                            traceData.getTraceId(), traceData.getChaosColor(), traceData.getServiceHop());
                    traceData.setServiceHop(traceData.getServiceHop() + 1);
                    traceData.setOriginService(serviceName);
                    TraceContext.set(traceData);
                    chain.doFilter(request, response);
                    return;
                }
            }

            traceId = httpRequest.getHeader(TraceContext.HEADER_TRACE_ID);
            String chaosColor = httpRequest.getHeader(TraceContext.HEADER_CHAOS_COLOR);
            String hopStr = httpRequest.getHeader(TraceContext.HEADER_SERVICE_HOP);

            int serviceHop = 0;
            if (hopStr != null && !hopStr.isEmpty()) {
                try {
                    serviceHop = Integer.parseInt(hopStr);
                } catch (NumberFormatException e) {
                    serviceHop = 0;
                }
            }

            if (traceId == null || traceId.isEmpty()) {
                traceId = ColorGenerator.generateTraceId();
            }

            if (chaosColor == null || !ColorGenerator.isValidHexColor(chaosColor)) {
                chaosColor = ColorGenerator.generateHexColor();
                log.info("Generated new chaos color: {} for trace: {}", chaosColor, traceId);
            }

            serviceHop++;

            traceData = new TraceContext.TraceData(
                    traceId,
                    chaosColor,
                    serviceHop,
                    serviceName
            );

            TraceContext.set(traceData);

            log.debug("Trace context set - traceId: {}, color: {}, hop: {}", traceId, chaosColor, serviceHop);

            chain.doFilter(request, response);

        } finally {
            TraceContext.remove();
        }
    }
}
