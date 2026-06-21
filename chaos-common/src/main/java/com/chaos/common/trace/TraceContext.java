package com.chaos.common.trace;

import java.util.ArrayList;
import java.util.List;

public class TraceContext {

    private static final ThreadLocal<TraceData> TRACE_DATA = new ThreadLocal<>();

    public static final String HEADER_TRACE_ID = "X-Trace-Id";
    public static final String HEADER_CHAOS_COLOR = "X-Chaos-Color";
    public static final String HEADER_SERVICE_HOP = "X-Service-Hop";

    private static volatile TraceStoreBridge traceStoreBridge;

    private TraceContext() {
    }

    public static void setTraceStoreBridge(TraceStoreBridge bridge) {
        traceStoreBridge = bridge;
    }

    public static TraceData get() {
        return TRACE_DATA.get();
    }

    public static void set(TraceData traceData) {
        TRACE_DATA.set(traceData);
        if (traceStoreBridge != null && traceData != null) {
            traceStoreBridge.persistTraceData(traceData.getTraceId(), traceData);
        }
    }

    public static void remove() {
        TraceData data = TRACE_DATA.get();
        if (traceStoreBridge != null && data != null) {
            traceStoreBridge.persistTraceData(data.getTraceId(), data);
        }
        TRACE_DATA.remove();
    }

    public static String getTraceId() {
        TraceData data = TRACE_DATA.get();
        return data != null ? data.getTraceId() : null;
    }

    public static String getChaosColor() {
        TraceData data = TRACE_DATA.get();
        return data != null ? data.getChaosColor() : null;
    }

    public static FaultInstruction getFaultInstruction() {
        TraceData data = TRACE_DATA.get();
        return data != null ? data.getFaultInstruction() : null;
    }

    public static void setFaultInstruction(FaultInstruction instruction) {
        TraceData data = TRACE_DATA.get();
        if (data != null) {
            data.setFaultInstruction(instruction);
        }
    }

    public static void addLogSnippet(String level, String service, String message) {
        TraceData data = TRACE_DATA.get();
        if (data != null) {
            LogSnippet snippet = new LogSnippet(level, service, message);
            data.addLogSnippet(snippet);
            if (traceStoreBridge != null) {
                traceStoreBridge.appendLogSnippet(data.getTraceId(), snippet);
            }
        }
    }

    public static void recordServiceCall(String serviceName, long startTime, long endTime, boolean success) {
        TraceData data = TRACE_DATA.get();
        if (data != null) {
            ServiceCall call = new ServiceCall(serviceName, startTime, endTime, success);
            data.addServiceCall(call);
            if (traceStoreBridge != null) {
                traceStoreBridge.appendServiceCall(data.getTraceId(), call);
                traceStoreBridge.updateServiceStatus(data.getTraceId(), serviceName,
                        success ? "COMPLETED" : "FAILED", endTime);
            }
        }
    }

    public static void recordDatabaseOperation(String tableName, String operation, Object rowId) {
        TraceData data = TRACE_DATA.get();
        if (data != null) {
            DatabaseOperation op = new DatabaseOperation(tableName, operation, rowId, data.getChaosColor());
            data.addDatabaseOperation(op);
            if (traceStoreBridge != null) {
                traceStoreBridge.appendDatabaseOperation(data.getTraceId(), op);
            }
        }
    }

    public static TraceData loadFromStore(String traceId) {
        if (traceStoreBridge != null) {
            return traceStoreBridge.loadTraceData(traceId);
        }
        return null;
    }

    public static class TraceData {
        private String traceId;
        private String chaosColor;
        private int serviceHop;
        private String originService;
        private FaultInstruction faultInstruction;
        private List<ServiceCall> serviceCalls;
        private List<DatabaseOperation> databaseOperations;
        private List<LogSnippet> logSnippets;

        public TraceData() {
            this.serviceCalls = new ArrayList<>();
            this.databaseOperations = new ArrayList<>();
            this.logSnippets = new ArrayList<>();
        }

        public TraceData(String traceId, String chaosColor, int serviceHop, String originService) {
            this.traceId = traceId;
            this.chaosColor = chaosColor;
            this.serviceHop = serviceHop;
            this.originService = originService;
            this.serviceCalls = new ArrayList<>();
            this.databaseOperations = new ArrayList<>();
            this.logSnippets = new ArrayList<>();
        }

        public void addServiceCall(ServiceCall call) {
            this.serviceCalls.add(call);
        }

        public void addDatabaseOperation(DatabaseOperation op) {
            this.databaseOperations.add(op);
        }

        public void addLogSnippet(LogSnippet snippet) {
            this.logSnippets.add(snippet);
            if (this.logSnippets.size() > 100) {
                this.logSnippets.remove(0);
            }
        }

        public String getTraceId() { return traceId; }
        public void setTraceId(String traceId) { this.traceId = traceId; }
        public String getChaosColor() { return chaosColor; }
        public void setChaosColor(String chaosColor) { this.chaosColor = chaosColor; }
        public int getServiceHop() { return serviceHop; }
        public void setServiceHop(int serviceHop) { this.serviceHop = serviceHop; }
        public String getOriginService() { return originService; }
        public void setOriginService(String originService) { this.originService = originService; }
        public FaultInstruction getFaultInstruction() { return faultInstruction; }
        public void setFaultInstruction(FaultInstruction faultInstruction) { this.faultInstruction = faultInstruction; }
        public List<ServiceCall> getServiceCalls() { return serviceCalls; }
        public void setServiceCalls(List<ServiceCall> serviceCalls) { this.serviceCalls = serviceCalls; }
        public List<DatabaseOperation> getDatabaseOperations() { return databaseOperations; }
        public void setDatabaseOperations(List<DatabaseOperation> databaseOperations) { this.databaseOperations = databaseOperations; }
        public List<LogSnippet> getLogSnippets() { return logSnippets; }
        public void setLogSnippets(List<LogSnippet> logSnippets) { this.logSnippets = logSnippets; }
    }

    public enum FaultType {
        DELAY, EXCEPTION, EMPTY_RESPONSE, NONE
    }

    public static class FaultInstruction {
        private FaultType faultType;
        private long delayMs;
        private String exceptionClass;
        private String exceptionMessage;
        private String targetService;
        private boolean enabled;

        public FaultInstruction() {
            this.faultType = FaultType.NONE;
            this.enabled = false;
        }

        public FaultInstruction(FaultType faultType, String targetService) {
            this.faultType = faultType;
            this.targetService = targetService;
            this.enabled = true;
        }

        public static FaultInstruction delay(long delayMs, String targetService) {
            FaultInstruction f = new FaultInstruction(FaultType.DELAY, targetService);
            f.delayMs = delayMs;
            return f;
        }

        public static FaultInstruction exception(String exceptionClass, String message, String targetService) {
            FaultInstruction f = new FaultInstruction(FaultType.EXCEPTION, targetService);
            f.exceptionClass = exceptionClass;
            f.exceptionMessage = message;
            return f;
        }

        public static FaultInstruction emptyResponse(String targetService) {
            return new FaultInstruction(FaultType.EMPTY_RESPONSE, targetService);
        }

        public boolean shouldTriggerForService(String serviceName) {
            return enabled && faultType != FaultType.NONE
                    && (targetService == null || targetService.equals(serviceName));
        }

        public FaultType getFaultType() { return faultType; }
        public void setFaultType(FaultType faultType) { this.faultType = faultType; }
        public long getDelayMs() { return delayMs; }
        public void setDelayMs(long delayMs) { this.delayMs = delayMs; }
        public String getExceptionClass() { return exceptionClass; }
        public void setExceptionClass(String exceptionClass) { this.exceptionClass = exceptionClass; }
        public String getExceptionMessage() { return exceptionMessage; }
        public void setExceptionMessage(String exceptionMessage) { this.exceptionMessage = exceptionMessage; }
        public String getTargetService() { return targetService; }
        public void setTargetService(String targetService) { this.targetService = targetService; }
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }

    public static class LogSnippet {
        private String level;
        private String service;
        private String message;
        private long timestamp;

        public LogSnippet() {
            this.timestamp = System.currentTimeMillis();
        }

        public LogSnippet(String level, String service, String message) {
            this.level = level;
            this.service = service;
            this.message = message;
            this.timestamp = System.currentTimeMillis();
        }

        public String getLevel() { return level; }
        public void setLevel(String level) { this.level = level; }
        public String getService() { return service; }
        public void setService(String service) { this.service = service; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    }

    public static class ServiceCall {
        private String serviceName;
        private long startTime;
        private long endTime;
        private long duration;
        private boolean success;

        public ServiceCall() {}

        public ServiceCall(String serviceName, long startTime, long endTime, boolean success) {
            this.serviceName = serviceName;
            this.startTime = startTime;
            this.endTime = endTime;
            this.duration = endTime - startTime;
            this.success = success;
        }

        public String getServiceName() { return serviceName; }
        public void setServiceName(String serviceName) { this.serviceName = serviceName; }
        public long getStartTime() { return startTime; }
        public void setStartTime(long startTime) { this.startTime = startTime; }
        public long getEndTime() { return endTime; }
        public void setEndTime(long endTime) { this.endTime = endTime; this.duration = endTime - startTime; }
        public long getDuration() { return duration; }
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
    }

    public static class DatabaseOperation {
        private String tableName;
        private String operation;
        private Object rowId;
        private String chaosColor;
        private long timestamp;

        public DatabaseOperation() {
            this.timestamp = System.currentTimeMillis();
        }

        public DatabaseOperation(String tableName, String operation, Object rowId, String chaosColor) {
            this.tableName = tableName;
            this.operation = operation;
            this.rowId = rowId;
            this.chaosColor = chaosColor;
            this.timestamp = System.currentTimeMillis();
        }

        public String getTableName() { return tableName; }
        public void setTableName(String tableName) { this.tableName = tableName; }
        public String getOperation() { return operation; }
        public void setOperation(String operation) { this.operation = operation; }
        public Object getRowId() { return rowId; }
        public void setRowId(Object rowId) { this.rowId = rowId; }
        public String getChaosColor() { return chaosColor; }
        public void setChaosColor(String chaosColor) { this.chaosColor = chaosColor; }
        public long getTimestamp() { return timestamp; }
    }
}
