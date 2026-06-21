package com.chaos.redis.store;

import com.chaos.common.trace.TraceContext;
import com.chaos.redis.fallback.LocalMemoryTraceStore;
import com.chaos.redis.fallback.AsyncDiskPersister;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisCallback;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class RedisTraceStore implements TraceStore {

    private static final Logger log = LoggerFactory.getLogger(RedisTraceStore.class);

    private static final String KEY_PREFIX = "chaos:trace:";
    private static final String COLOR_INDEX_PREFIX = "chaos:color:";
    private static final String SERVICE_STATUS_PREFIX = "chaos:status:";
    private static final String ACTIVE_TRACES_KEY = "chaos:active-traces";
    private static final String STREAM_LOGS = "chaos:stream:logs";
    private static final String STREAM_TOPOLOGY = "chaos:stream:topology";
    private static final long TRACE_TTL_HOURS = 24;
    private static final long ACTIVE_TRACE_TTL_SECONDS = 300;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final LocalMemoryTraceStore fallback;
    private final AsyncDiskPersister diskPersister;
    private volatile boolean redisAvailable = true;
    private volatile long lastFailureTime = 0;
    private static final long RETRY_INTERVAL_MS = 30_000;

    public RedisTraceStore(StringRedisTemplate redisTemplate,
                           LocalMemoryTraceStore fallback,
                           AsyncDiskPersister diskPersister) {
        this.redisTemplate = redisTemplate;
        this.fallback = fallback;
        this.diskPersister = diskPersister;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @Override
    public void saveTraceData(String traceId, TraceContext.TraceData traceData) {
        if (!shouldTryRedis()) {
            fallbackWithDiskFallback("saveTraceData", traceId, traceData);
            return;
        }

        try {
            String dataJson = objectMapper.writeValueAsString(traceData);

            HashOperations<String, String, String> hashOps = redisTemplate.opsForHash();
            String key = KEY_PREFIX + traceId;

            Map<String, String> fields = new HashMap<>();
            fields.put("traceId", traceData.getTraceId());
            fields.put("chaosColor", traceData.getChaosColor());
            fields.put("serviceHop", String.valueOf(traceData.getServiceHop()));
            fields.put("originService", traceData.getOriginService());
            fields.put("data", dataJson);
            if (traceData.getFaultInstruction() != null) {
                fields.put("faultType", traceData.getFaultInstruction().getFaultType().name());
            }

            hashOps.putAll(key, fields);
            redisTemplate.expire(key, TRACE_TTL_HOURS, TimeUnit.HOURS);

            String colorKey = COLOR_INDEX_PREFIX + traceData.getChaosColor();
            redisTemplate.opsForSet().add(colorKey, traceId);
            redisTemplate.expire(colorKey, TRACE_TTL_HOURS, TimeUnit.HOURS);

            redisTemplate.opsForZSet().add(ACTIVE_TRACES_KEY, traceId, System.currentTimeMillis());
            redisTemplate.expire(ACTIVE_TRACES_KEY, ACTIVE_TRACE_TTL_SECONDS, TimeUnit.SECONDS);

            publishTopologyUpdate(traceId, traceData);

            markRedisAvailable();
            log.debug("Trace data saved to Redis - traceId: {}, color: {}", traceId, traceData.getChaosColor());
        } catch (Exception e) {
            markRedisFailed();
            fallbackWithDiskFallback("saveTraceData", traceId, traceData);
        }
    }

    @Override
    public TraceContext.TraceData loadTraceData(String traceId) {
        if (!shouldTryRedis()) {
            return fallback.loadTraceData(traceId);
        }

        try {
            HashOperations<String, String, String> hashOps = redisTemplate.opsForHash();
            String key = KEY_PREFIX + traceId;
            Map<String, String> fields = hashOps.entries(key);

            if (fields == null || fields.isEmpty()) {
                TraceContext.TraceData fallbackData = fallback.loadTraceData(traceId);
                if (fallbackData != null) {
                    saveTraceData(traceId, fallbackData);
                }
                markRedisAvailable();
                return fallbackData;
            }

            String dataJson = fields.get("data");
            if (dataJson != null) {
                TraceContext.TraceData traceData = objectMapper.readValue(dataJson, TraceContext.TraceData.class);
                markRedisAvailable();
                return traceData;
            }

            TraceContext.TraceData traceData = new TraceContext.TraceData();
            traceData.setTraceId(fields.get("traceId"));
            traceData.setChaosColor(fields.get("chaosColor"));
            traceData.setServiceHop(Integer.parseInt(fields.getOrDefault("serviceHop", "0")));
            traceData.setOriginService(fields.get("originService"));

            markRedisAvailable();
            return traceData;
        } catch (Exception e) {
            markRedisFailed();
            return fallback.loadTraceData(traceId);
        }
    }

    @Override
    public void appendServiceCall(String traceId, TraceContext.ServiceCall serviceCall) {
        if (!shouldTryRedis()) {
            fallback.appendServiceCall(traceId, serviceCall);
            diskPersister.persistServiceCall(traceId, serviceCall);
            return;
        }

        try {
            TraceContext.TraceData traceData = loadTraceData(traceId);
            if (traceData != null) {
                traceData.addServiceCall(serviceCall);
                saveTraceData(traceId, traceData);
            }
            markRedisAvailable();
        } catch (Exception e) {
            markRedisFailed();
            fallback.appendServiceCall(traceId, serviceCall);
            diskPersister.persistServiceCall(traceId, serviceCall);
        }
    }

    @Override
    public void appendDatabaseOperation(String traceId, TraceContext.DatabaseOperation databaseOperation) {
        if (!shouldTryRedis()) {
            fallback.appendDatabaseOperation(traceId, databaseOperation);
            diskPersister.persistDatabaseOperation(traceId, databaseOperation);
            return;
        }

        try {
            TraceContext.TraceData traceData = loadTraceData(traceId);
            if (traceData != null) {
                traceData.addDatabaseOperation(databaseOperation);
                saveTraceData(traceId, traceData);
            }
            markRedisAvailable();
        } catch (Exception e) {
            markRedisFailed();
            fallback.appendDatabaseOperation(traceId, databaseOperation);
            diskPersister.persistDatabaseOperation(traceId, databaseOperation);
        }
    }

    @Override
    public void appendLogSnippet(String traceId, TraceContext.LogSnippet logSnippet) {
        if (!shouldTryRedis()) {
            fallback.appendLogSnippet(traceId, logSnippet);
            diskPersister.persistLogSnippet(traceId, logSnippet);
            return;
        }

        try {
            TraceContext.TraceData traceData = loadTraceData(traceId);
            if (traceData != null) {
                traceData.addLogSnippet(logSnippet);
                saveTraceData(traceId, traceData);
            }

            publishLogStream(traceId, logSnippet);

            markRedisAvailable();
        } catch (Exception e) {
            markRedisFailed();
            fallback.appendLogSnippet(traceId, logSnippet);
            diskPersister.persistLogSnippet(traceId, logSnippet);
        }
    }

    @Override
    public void updateServiceStatus(String traceId, String serviceName, String status, long timestamp) {
        if (!shouldTryRedis()) {
            fallback.updateServiceStatus(traceId, serviceName, status, timestamp);
            diskPersister.persistServiceStatus(traceId, serviceName, status, timestamp);
            return;
        }

        try {
            String key = SERVICE_STATUS_PREFIX + traceId;
            HashOperations<String, String, String> hashOps = redisTemplate.opsForHash();
            hashOps.put(key, serviceName, status + "@" + timestamp);
            redisTemplate.expire(key, TRACE_TTL_HOURS, TimeUnit.HOURS);
            markRedisAvailable();
        } catch (Exception e) {
            markRedisFailed();
            fallback.updateServiceStatus(traceId, serviceName, status, timestamp);
            diskPersister.persistServiceStatus(traceId, serviceName, status, timestamp);
        }
    }

    @Override
    public List<TraceContext.TraceData> findByChaosColor(String chaosColor) {
        if (!shouldTryRedis()) {
            return fallback.findByChaosColor(chaosColor);
        }

        try {
            String colorKey = COLOR_INDEX_PREFIX + chaosColor;
            Set<String> traceIds = redisTemplate.opsForSet().members(colorKey);

            if (traceIds == null || traceIds.isEmpty()) {
                markRedisAvailable();
                return fallback.findByChaosColor(chaosColor);
            }

            List<TraceContext.TraceData> results = new ArrayList<>();
            for (String traceId : traceIds) {
                TraceContext.TraceData data = loadTraceData(traceId);
                if (data != null) {
                    results.add(data);
                }
            }
            markRedisAvailable();
            return results;
        } catch (Exception e) {
            markRedisFailed();
            return fallback.findByChaosColor(chaosColor);
        }
    }

    @Override
    public List<TraceContext.TraceData> findActiveTraces() {
        if (!shouldTryRedis()) {
            return fallback.loadAll();
        }

        try {
            long threshold = System.currentTimeMillis() - ACTIVE_TRACE_TTL_SECONDS * 1000;
            Set<String> traceIds = redisTemplate.opsForZSet().rangeByScore(ACTIVE_TRACES_KEY, threshold, Double.MAX_VALUE);

            List<TraceContext.TraceData> results = new ArrayList<>();
            if (traceIds != null) {
                for (String traceId : traceIds) {
                    TraceContext.TraceData data = loadTraceData(traceId);
                    if (data != null) {
                        results.add(data);
                    }
                }
            }
            markRedisAvailable();
            return results;
        } catch (Exception e) {
            markRedisFailed();
            return fallback.loadAll();
        }
    }

    @Override
    public boolean isAvailable() {
        return redisAvailable;
    }

    @Override
    public String getStoreType() {
        return redisAvailable ? "REDIS" : "LOCAL_MEMORY+FALLBACK";
    }

    private void publishTopologyUpdate(String traceId, TraceContext.TraceData traceData) {
        try {
            Map<String, String> streamData = new HashMap<>();
            streamData.put("traceId", traceId);
            streamData.put("chaosColor", traceData.getChaosColor());
            streamData.put("serviceHop", String.valueOf(traceData.getServiceHop()));
            streamData.put("originService", traceData.getOriginService());
            streamData.put("timestamp", String.valueOf(System.currentTimeMillis()));
            streamData.put("serviceCount", String.valueOf(traceData.getServiceCalls().size()));
            if (traceData.getFaultInstruction() != null) {
                streamData.put("faultType", traceData.getFaultInstruction().getFaultType().name());
            }
            redisTemplate.opsForStream().add(STREAM_TOPOLOGY, streamData);
        } catch (Exception e) {
            log.debug("Failed to publish topology update", e);
        }
    }

    private void publishLogStream(String traceId, TraceContext.LogSnippet snippet) {
        try {
            Map<String, String> streamData = new HashMap<>();
            streamData.put("traceId", traceId);
            streamData.put("level", snippet.getLevel());
            streamData.put("service", snippet.getService());
            streamData.put("message", snippet.getMessage());
            streamData.put("timestamp", String.valueOf(snippet.getTimestamp()));
            redisTemplate.opsForStream().add(STREAM_LOGS, streamData);
        } catch (Exception e) {
            log.debug("Failed to publish log stream", e);
        }
    }

    private boolean shouldTryRedis() {
        if (redisAvailable) {
            return true;
        }
        long elapsed = System.currentTimeMillis() - lastFailureTime;
        if (elapsed > RETRY_INTERVAL_MS) {
            try {
                String result = redisTemplate.execute((RedisCallback<String>) connection -> {
                    return connection.ping();
                });
                if (result != null) {
                    markRedisAvailable();
                    promoteFallbackToRedis();
                    return true;
                }
            } catch (Exception e) {
                lastFailureTime = System.currentTimeMillis();
                log.debug("Redis still unavailable, using fallback store");
                return false;
            }
        }
        return false;
    }

    private void markRedisAvailable() {
        if (!redisAvailable) {
            redisAvailable = true;
            log.info("Redis connection restored - switching back from fallback");
        }
    }

    private void markRedisFailed() {
        if (redisAvailable) {
            redisAvailable = false;
            lastFailureTime = System.currentTimeMillis();
            log.warn("Redis connection lost - switching to local memory fallback + async disk persistence");
        }
    }

    private void fallbackWithDiskFallback(String operation, String traceId, TraceContext.TraceData traceData) {
        fallback.saveTraceData(traceId, traceData);
        diskPersister.persistTraceData(traceId, traceData);
    }

    private void promoteFallbackToRedis() {
        try {
            List<TraceContext.TraceData> allData = fallback.loadAll();
            if (!allData.isEmpty()) {
                log.info("Promoting {} fallback trace records to Redis", allData.size());
                for (TraceContext.TraceData data : allData) {
                    saveTraceData(data.getTraceId(), data);
                }
                fallback.clear();
                log.info("Fallback data promoted to Redis and local cache cleared");
            }
        } catch (Exception e) {
            log.error("Failed to promote fallback data to Redis", e);
        }
    }
}
