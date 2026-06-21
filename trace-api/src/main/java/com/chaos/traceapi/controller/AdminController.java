package com.chaos.traceapi.controller;

import com.chaos.common.trace.TraceContext;
import com.chaos.redis.store.TraceStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private static final Logger log = LoggerFactory.getLogger(AdminController.class);
    private static final String STREAM_LOGS = "chaos:stream:logs";
    private static final String STREAM_TOPOLOGY = "chaos:stream:topology";

    @Autowired
    private TraceStore traceStore;

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    // ==================== 故障注入配置 API ====================

    @PostMapping("/fault/by-trace/{traceId}")
    public ResponseEntity<Map<String, Object>> setFaultByTraceId(
            @PathVariable("traceId") String traceId,
            @RequestBody Map<String, Object> request) {
        log.info("Setting fault instruction for traceId: {}, request: {}", traceId, request);

        TraceContext.TraceData traceData = traceStore.loadTraceData(traceId);
        if (traceData == null) {
            Map<String, Object> resp = new HashMap<>();
            resp.put("success", false);
            resp.put("message", "Trace not found: " + traceId);
            return ResponseEntity.badRequest().body(resp);
        }

        TraceContext.FaultInstruction fault = buildFaultInstruction(request);
        traceData.setFaultInstruction(fault);
        traceStore.saveTraceData(traceId, traceData);

        Map<String, Object> resp = new HashMap<>();
        resp.put("success", true);
        resp.put("traceId", traceId);
        resp.put("faultInstruction", fault);
        resp.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/fault/by-color/{color}")
    public ResponseEntity<Map<String, Object>> setFaultByColor(
            @PathVariable("color") String color,
            @RequestBody Map<String, Object> request) {
        log.info("Setting fault instruction for color: {}, request: {}", color, request);

        List<TraceContext.TraceData> traces = traceStore.findByChaosColor(color);
        if (traces == null || traces.isEmpty()) {
            Map<String, Object> resp = new HashMap<>();
            resp.put("success", false);
            resp.put("message", "No traces found for color: " + color);
            return ResponseEntity.badRequest().body(resp);
        }

        TraceContext.FaultInstruction fault = buildFaultInstruction(request);
        int updated = 0;
        for (TraceContext.TraceData traceData : traces) {
            traceData.setFaultInstruction(fault);
            traceStore.saveTraceData(traceData.getTraceId(), traceData);
            updated++;
        }

        Map<String, Object> resp = new HashMap<>();
        resp.put("success", true);
        resp.put("chaosColor", color);
        resp.put("updatedTraces", updated);
        resp.put("faultInstruction", fault);
        resp.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/fault/clear/{traceId}")
    public ResponseEntity<Map<String, Object>> clearFault(@PathVariable("traceId") String traceId) {
        log.info("Clearing fault instruction for traceId: {}", traceId);

        TraceContext.TraceData traceData = traceStore.loadTraceData(traceId);
        if (traceData == null) {
            Map<String, Object> resp = new HashMap<>();
            resp.put("success", false);
            resp.put("message", "Trace not found: " + traceId);
            return ResponseEntity.badRequest().body(resp);
        }

        traceData.setFaultInstruction(new TraceContext.FaultInstruction());
        traceStore.saveTraceData(traceId, traceData);

        Map<String, Object> resp = new HashMap<>();
        resp.put("success", true);
        resp.put("traceId", traceId);
        resp.put("message", "Fault instruction cleared");
        resp.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(resp);
    }

    private TraceContext.FaultInstruction buildFaultInstruction(Map<String, Object> request) {
        String typeStr = (String) request.getOrDefault("faultType", "NONE");
        TraceContext.FaultType faultType;
        try {
            faultType = TraceContext.FaultType.valueOf(typeStr.toUpperCase());
        } catch (Exception e) {
            faultType = TraceContext.FaultType.NONE;
        }

        String targetService = (String) request.getOrDefault("targetService", "service-b");

        if (faultType == TraceContext.FaultType.DELAY) {
            long delayMs = Long.parseLong(request.getOrDefault("delayMs", "3000").toString());
            return TraceContext.FaultInstruction.delay(delayMs, targetService);
        } else if (faultType == TraceContext.FaultType.EXCEPTION) {
            String exClass = (String) request.getOrDefault("exceptionClass", "java.lang.RuntimeException");
            String exMsg = (String) request.getOrDefault("exceptionMessage", "Chaos injected fault");
            return TraceContext.FaultInstruction.exception(exClass, exMsg, targetService);
        } else if (faultType == TraceContext.FaultType.EMPTY_RESPONSE) {
            return TraceContext.FaultInstruction.emptyResponse(targetService);
        } else {
            return new TraceContext.FaultInstruction();
        }
    }

    // ==================== 拓扑图数据 API ====================

    @GetMapping("/topology/active")
    public ResponseEntity<Map<String, Object>> getActiveTopology() {
        log.debug("Fetching active topology");

        List<TraceContext.TraceData> activeTraces = traceStore.findActiveTraces();

        Map<String, Object> topology = new HashMap<>();
        List<Map<String, Object>> nodes = new ArrayList<>();
        List<Map<String, Object>> edges = new ArrayList<>();

        Set<String> addedServices = new HashSet<>();
        String[] fixedServices = {"service-a", "service-b", "service-c"};
        int[] positions = {0, 1, 2};

        for (int i = 0; i < fixedServices.length; i++) {
            String svc = fixedServices[i];
            if (!addedServices.contains(svc)) {
                Map<String, Object> node = new HashMap<>();
                node.put("id", svc);
                node.put("name", svc);
                node.put("category", i);
                node.put("symbolSize", 60);
                node.put("activeTraces", new ArrayList<Map<String, Object>>());
                nodes.add(node);
                addedServices.add(svc);
            }
        }

        edges.add(buildEdge("service-a", "service-b"));
        edges.add(buildEdge("service-b", "service-c"));

        for (TraceContext.TraceData trace : activeTraces) {
            Map<String, Object> traceInfo = new HashMap<>();
            traceInfo.put("traceId", trace.getTraceId());
            traceInfo.put("chaosColor", trace.getChaosColor());
            traceInfo.put("serviceHop", trace.getServiceHop());
            traceInfo.put("originService", trace.getOriginService());

            if (trace.getFaultInstruction() != null && trace.getFaultInstruction().isEnabled()) {
                Map<String, Object> faultInfo = new HashMap<>();
                faultInfo.put("type", trace.getFaultInstruction().getFaultType().name());
                faultInfo.put("targetService", trace.getFaultInstruction().getTargetService());
                if (trace.getFaultInstruction().getDelayMs() > 0) {
                    faultInfo.put("delayMs", trace.getFaultInstruction().getDelayMs());
                }
                if (trace.getFaultInstruction().getExceptionClass() != null) {
                    faultInfo.put("exceptionClass", trace.getFaultInstruction().getExceptionClass());
                }
                traceInfo.put("fault", faultInfo);
            }

            for (Map<String, Object> node : nodes) {
                String nodeId = (String) node.get("id");
                boolean tracePassed = false;
                for (TraceContext.ServiceCall call : trace.getServiceCalls()) {
                    if (call.getServiceName().equals(nodeId)) {
                        tracePassed = true;
                        break;
                    }
                }
                if (trace.getOriginService() != null && trace.getOriginService().equals(nodeId)) {
                    tracePassed = true;
                }

                if (tracePassed) {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> nodeTraces = (List<Map<String, Object>>) node.get("activeTraces");
                    nodeTraces.add(traceInfo);
                }
            }
        }

        for (Map<String, Object> node : nodes) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> nodeTraces = (List<Map<String, Object>>) node.get("activeTraces");
            if (!nodeTraces.isEmpty()) {
                node.put("chaosColor", nodeTraces.get(nodeTraces.size() - 1).get("chaosColor"));
                node.put("itemStyle", buildItemStyle((String) nodeTraces.get(nodeTraces.size() - 1).get("chaosColor")));
            } else {
                node.put("itemStyle", buildItemStyle("#cccccc"));
            }
        }

        topology.put("nodes", nodes);
        topology.put("edges", edges);
        topology.put("totalActiveTraces", activeTraces.size());
        topology.put("timestamp", Instant.now().toString());
        topology.put("storeType", traceStore.getStoreType());

        return ResponseEntity.ok(topology);
    }

    private Map<String, Object> buildEdge(String source, String target) {
        Map<String, Object> edge = new HashMap<>();
        edge.put("source", source);
        edge.put("target", target);
        edge.put("lineStyle", Collections.singletonMap("width", 3));
        return edge;
    }

    private Map<String, Object> buildItemStyle(String color) {
        Map<String, Object> style = new HashMap<>();
        style.put("color", color);
        style.put("borderColor", "#333");
        style.put("borderWidth", 2);
        return style;
    }

    // ==================== 实时日志查询 API ====================

    @GetMapping("/logs/{traceId}")
    public ResponseEntity<Map<String, Object>> getLogsByTraceId(@PathVariable("traceId") String traceId) {
        log.debug("Fetching logs for traceId: {}", traceId);

        TraceContext.TraceData traceData = traceStore.loadTraceData(traceId);
        Map<String, Object> resp = new HashMap<>();
        resp.put("traceId", traceId);

        if (traceData != null) {
            resp.put("logs", traceData.getLogSnippets());
            resp.put("chaosColor", traceData.getChaosColor());
        } else {
            resp.put("logs", Collections.emptyList());
        }
        resp.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(resp);
    }

    @GetMapping("/logs/realtime")
    public ResponseEntity<Map<String, Object>> getRealtimeLogs(
            @RequestParam(value = "service", required = false) String service,
            @RequestParam(value = "limit", defaultValue = "50") int limit) {
        log.debug("Fetching realtime logs - service: {}, limit: {}", service, limit);

        List<Map<String, Object>> logs = new ArrayList<>();

        if (redisTemplate != null) {
            try {
                List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream()
                        .read(StreamOffset.fromStart(STREAM_LOGS));
                if (records != null) {
                    int start = Math.max(0, records.size() - limit);
                    for (int i = start; i < records.size(); i++) {
                        MapRecord<String, Object, Object> record = records.get(i);
                        Map<Object, Object> value = record.getValue();
                        String logService = value.get("service") != null ? value.get("service").toString() : "";
                        if (service == null || service.equals(logService)) {
                            Map<String, Object> logEntry = new HashMap<>();
                            logEntry.put("traceId", value.get("traceId"));
                            logEntry.put("level", value.get("level"));
                            logEntry.put("service", logService);
                            logEntry.put("message", value.get("message"));
                            logEntry.put("timestamp", value.get("timestamp"));
                            logs.add(logEntry);
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("Failed to read from Redis stream, using fallback");
            }
        }

        List<TraceContext.TraceData> allTraces = traceStore.findActiveTraces();
        Set<String> addedKeys = new HashSet<>();
        for (TraceContext.TraceData trace : allTraces) {
            for (TraceContext.LogSnippet snippet : trace.getLogSnippets()) {
                if (service == null || service.equals(snippet.getService())) {
                    String key = snippet.getTimestamp() + "_" + snippet.getMessage();
                    if (!addedKeys.contains(key)) {
                        Map<String, Object> logEntry = new HashMap<>();
                        logEntry.put("traceId", trace.getTraceId());
                        logEntry.put("level", snippet.getLevel());
                        logEntry.put("service", snippet.getService());
                        logEntry.put("message", snippet.getMessage());
                        logEntry.put("timestamp", snippet.getTimestamp());
                        logs.add(logEntry);
                        addedKeys.add(key);
                    }
                }
            }
        }

        logs.sort((a, b) -> Long.compare(
                Long.parseLong(a.get("timestamp").toString()),
                Long.parseLong(b.get("timestamp").toString())
        ));

        if (logs.size() > limit) {
            logs = logs.subList(logs.size() - limit, logs.size());
        }

        Map<String, Object> resp = new HashMap<>();
        resp.put("logs", logs);
        resp.put("total", logs.size());
        resp.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(resp);
    }

    @GetMapping("/traces/active")
    public ResponseEntity<Map<String, Object>> getActiveTraces() {
        log.debug("Fetching active traces");

        List<TraceContext.TraceData> activeTraces = traceStore.findActiveTraces();
        List<Map<String, Object>> simplified = new ArrayList<>();

        for (TraceContext.TraceData trace : activeTraces) {
            Map<String, Object> t = new HashMap<>();
            t.put("traceId", trace.getTraceId());
            t.put("chaosColor", trace.getChaosColor());
            t.put("serviceHop", trace.getServiceHop());
            t.put("originService", trace.getOriginService());
            t.put("serviceCalls", trace.getServiceCalls());
            if (trace.getFaultInstruction() != null && trace.getFaultInstruction().isEnabled()) {
                t.put("faultType", trace.getFaultInstruction().getFaultType().name());
                t.put("faultTargetService", trace.getFaultInstruction().getTargetService());
            }
            simplified.add(t);
        }

        Map<String, Object> resp = new HashMap<>();
        resp.put("traces", simplified);
        resp.put("total", simplified.size());
        resp.put("timestamp", Instant.now().toString());
        resp.put("storeType", traceStore.getStoreType());
        return ResponseEntity.ok(resp);
    }
}
