package com.chaos.redis.bridge;

import com.chaos.common.trace.TraceContext;
import com.chaos.common.trace.TraceStoreBridge;
import com.chaos.redis.store.TraceStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

@Component
public class RedisTraceStoreBridge implements TraceStoreBridge {

    private static final Logger log = LoggerFactory.getLogger(RedisTraceStoreBridge.class);

    @Autowired
    private TraceStore traceStore;

    @PostConstruct
    public void init() {
        TraceContext.setTraceStoreBridge(this);
        log.info("RedisTraceStoreBridge initialized and registered with TraceContext. Store type: {}",
                traceStore.getStoreType());
    }

    @Override
    public void persistTraceData(String traceId, TraceContext.TraceData traceData) {
        try {
            traceStore.saveTraceData(traceId, traceData);
        } catch (Exception e) {
            log.error("Failed to persist trace data to store - traceId: {}", traceId, e);
        }
    }

    @Override
    public TraceContext.TraceData loadTraceData(String traceId) {
        try {
            return traceStore.loadTraceData(traceId);
        } catch (Exception e) {
            log.error("Failed to load trace data from store - traceId: {}", traceId, e);
            return null;
        }
    }

    @Override
    public void appendServiceCall(String traceId, TraceContext.ServiceCall serviceCall) {
        try {
            traceStore.appendServiceCall(traceId, serviceCall);
        } catch (Exception e) {
            log.error("Failed to append service call - traceId: {}", traceId, e);
        }
    }

    @Override
    public void appendDatabaseOperation(String traceId, TraceContext.DatabaseOperation databaseOperation) {
        try {
            traceStore.appendDatabaseOperation(traceId, databaseOperation);
        } catch (Exception e) {
            log.error("Failed to append database operation - traceId: {}", traceId, e);
        }
    }

    @Override
    public void appendLogSnippet(String traceId, TraceContext.LogSnippet logSnippet) {
        try {
            traceStore.appendLogSnippet(traceId, logSnippet);
        } catch (Exception e) {
            log.error("Failed to append log snippet - traceId: {}", traceId, e);
        }
    }

    @Override
    public void updateServiceStatus(String traceId, String serviceName, String status, long timestamp) {
        try {
            traceStore.updateServiceStatus(traceId, serviceName, status, timestamp);
        } catch (Exception e) {
            log.error("Failed to update service status - traceId: {}, service: {}", traceId, serviceName, e);
        }
    }
}
