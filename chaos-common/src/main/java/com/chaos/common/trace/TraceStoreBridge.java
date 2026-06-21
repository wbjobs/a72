package com.chaos.common.trace;

public interface TraceStoreBridge {

    void persistTraceData(String traceId, TraceContext.TraceData traceData);

    TraceContext.TraceData loadTraceData(String traceId);

    void appendServiceCall(String traceId, TraceContext.ServiceCall serviceCall);

    void appendDatabaseOperation(String traceId, TraceContext.DatabaseOperation databaseOperation);

    void appendLogSnippet(String traceId, TraceContext.LogSnippet logSnippet);

    void updateServiceStatus(String traceId, String serviceName, String status, long timestamp);
}
