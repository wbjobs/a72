package com.chaos.servicec.interceptor;

import com.chaos.common.trace.TraceContext;
import com.chaos.servicec.service.TraceService;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

@Component
public class TraceResponseInterceptor implements HandlerInterceptor {

    @Autowired
    private TraceService traceService;

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response,
                           Object handler, ModelAndView modelAndView) throws Exception {
        TraceContext.TraceData traceData = TraceContext.get();
        if (traceData != null && traceData.getServiceHop() >= 3) {
            traceService.saveTraceRecord(traceData);
        }
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) throws Exception {
    }
}
