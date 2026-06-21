package com.chaos.redis.store;

import com.chaos.common.trace.TraceContext;
import java.util.List;

public interface TraceStore {

    void saveTraceData(String traceId, TraceContext.TraceData traceData);

    TraceContext.TraceData loadTraceData(String traceId);

    void appendServiceCall(String traceId, TraceContext.ServiceCall serviceCall);

    void appendDatabaseOperation(String traceId, TraceContext.DatabaseOperation databaseOperation);

    void appendLogSnippet(String traceId, TraceContext.LogSnippet logSnippet);

    void updateServiceStatus(String traceId, String serviceName, String status, long timestamp);

    List<TraceContext.TraceData> findByChaosColor(String chaosColor);

    List<TraceContext.TraceData> findActiveTraces();

    boolean isAvailable();

    String getStoreType();
}
