package com.chaos.common.interceptor;

import com.chaos.common.trace.TraceContext;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FeignTraceInterceptor implements RequestInterceptor {

    private static final Logger log = LoggerFactory.getLogger(FeignTraceInterceptor.class);

    @Override
    public void apply(RequestTemplate template) {
        TraceContext.TraceData traceData = TraceContext.get();

        if (traceData != null) {
            template.header(TraceContext.HEADER_TRACE_ID, traceData.getTraceId());
            template.header(TraceContext.HEADER_CHAOS_COLOR, traceData.getChaosColor());
            template.header(TraceContext.HEADER_SERVICE_HOP, String.valueOf(traceData.getServiceHop()));

            log.debug("Feign request - headers set: traceId={}, color={}, hop={}",
                    traceData.getTraceId(), traceData.getChaosColor(), traceData.getServiceHop());
        }
    }
}
