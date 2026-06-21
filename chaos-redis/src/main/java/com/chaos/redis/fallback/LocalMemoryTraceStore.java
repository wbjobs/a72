package com.chaos.redis.fallback;

import com.chaos.common.trace.TraceContext;
import com.chaos.redis.store.TraceStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class LocalMemoryTraceStore implements TraceStore {

    private static final Logger log = LoggerFactory.getLogger(LocalMemoryTraceStore.class);

    private static final int MAX_ENTRIES = 10000;

    private final ConcurrentHashMap<String, TraceContext.TraceData> traceDataMap = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<TraceContext.ServiceCall>> serviceCallBuffer = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<TraceContext.DatabaseOperation>> dbOpBuffer = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<TraceContext.LogSnippet>> logBuffer = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Map<String, String>> serviceStatusMap = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, List<String>> colorIndex = new ConcurrentHashMap<>();

    @Override
    public void saveTraceData(String traceId, TraceContext.TraceData traceData) {
        if (traceDataMap.size() >= MAX_ENTRIES) {
            evictOldest();
        }
        traceDataMap.put(traceId, traceData);

        if (traceData.getChaosColor() != null) {
            colorIndex.computeIfAbsent(traceData.getChaosColor(), k -> new ArrayList<>()).add(traceId);
        }

        log.debug("Trace data saved to local memory - traceId: {}, color: {}", traceId, traceData.getChaosColor());
    }

    @Override
    public TraceContext.TraceData loadTraceData(String traceId) {
        TraceContext.TraceData data = traceDataMap.get(traceId);

        if (data != null) {
            List<TraceContext.ServiceCall> bufferedCalls = serviceCallBuffer.get(traceId);
            if (bufferedCalls != null) {
                for (TraceContext.ServiceCall call : bufferedCalls) {
                    data.addServiceCall(call);
                }
            }

            List<TraceContext.DatabaseOperation> bufferedOps = dbOpBuffer.get(traceId);
            if (bufferedOps != null) {
                for (TraceContext.DatabaseOperation op : bufferedOps) {
                    data.addDatabaseOperation(op);
                }
            }

            List<TraceContext.LogSnippet> bufferedLogs = logBuffer.get(traceId);
            if (bufferedLogs != null) {
                for (TraceContext.LogSnippet log : bufferedLogs) {
                    data.addLogSnippet(log);
                }
            }
        }

        return data;
    }

    @Override
    public void appendServiceCall(String traceId, TraceContext.ServiceCall serviceCall) {
        serviceCallBuffer.computeIfAbsent(traceId, k -> new ArrayList<>()).add(serviceCall);
    }

    @Override
    public void appendDatabaseOperation(String traceId, TraceContext.DatabaseOperation databaseOperation) {
        dbOpBuffer.computeIfAbsent(traceId, k -> new ArrayList<>()).add(databaseOperation);
    }

    @Override
    public void appendLogSnippet(String traceId, TraceContext.LogSnippet logSnippet) {
        logBuffer.computeIfAbsent(traceId, k -> new ArrayList<>()).add(logSnippet);
    }

    @Override
    public void updateServiceStatus(String traceId, String serviceName, String status, long timestamp) {
        serviceStatusMap.computeIfAbsent(traceId, k -> new ConcurrentHashMap<>())
                .put(serviceName, status + "@" + timestamp);
    }

    @Override
    public List<TraceContext.TraceData> findByChaosColor(String chaosColor) {
        List<String> traceIds = colorIndex.get(chaosColor);
        if (traceIds == null) {
            return new ArrayList<>();
        }

        return traceIds.stream()
                .map(this::loadTraceData)
                .filter(d -> d != null)
                .collect(Collectors.toList());
    }

    @Override
    public List<TraceContext.TraceData> findActiveTraces() {
        return loadAll();
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public String getStoreType() {
        return "LOCAL_MEMORY";
    }

    public List<TraceContext.TraceData> loadAll() {
        return new ArrayList<>(traceDataMap.values());
    }

    public void clear() {
        traceDataMap.clear();
        serviceCallBuffer.clear();
        dbOpBuffer.clear();
        logBuffer.clear();
        serviceStatusMap.clear();
        colorIndex.clear();
    }

    public int size() {
        return traceDataMap.size();
    }

    private void evictOldest() {
        String oldestKey = traceDataMap.keys().nextElement();
        if (oldestKey != null) {
            TraceContext.TraceData removed = traceDataMap.remove(oldestKey);
            if (removed != null && removed.getChaosColor() != null) {
                List<String> ids = colorIndex.get(removed.getChaosColor());
                if (ids != null) {
                    ids.remove(oldestKey);
                }
            }
            serviceCallBuffer.remove(oldestKey);
            dbOpBuffer.remove(oldestKey);
            logBuffer.remove(oldestKey);
            serviceStatusMap.remove(oldestKey);
            log.debug("Evicted oldest trace entry: {}", oldestKey);
        }
    }
}
