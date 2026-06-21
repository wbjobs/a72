package com.chaos.servicec.service;

import com.chaos.common.trace.TraceContext;
import com.chaos.servicec.entity.TraceRecord;
import com.chaos.servicec.mapper.TraceRecordMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class TraceService {

    private static final Logger log = LoggerFactory.getLogger(TraceService.class);

    @Autowired
    private TraceRecordMapper traceRecordMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Async
    public void saveTraceRecord(TraceContext.TraceData traceData) {
        try {
            TraceRecord record = new TraceRecord();
            record.setTraceId(traceData.getTraceId());
            record.setChaosColor(traceData.getChaosColor());
            record.setServiceName(traceData.getOriginService());
            record.setServiceHop(traceData.getServiceHop());
            record.setTraceData(objectMapper.writeValueAsString(traceData));
            record.setCreatedAt(LocalDateTime.now());

            traceRecordMapper.insert(record);
            log.info("Trace record saved - traceId: {}, color: {}, hop: {}",
                    traceData.getTraceId(), traceData.getChaosColor(), traceData.getServiceHop());
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize trace data", e);
        }
    }

    public Map<String, Object> getTraceByTraceId(String traceId) {
        List<TraceRecord> records = traceRecordMapper.findByTraceId(traceId);
        return buildTraceResponse(records, traceId, null);
    }

    public Map<String, Object> getTraceByChaosColor(String chaosColor) {
        List<TraceRecord> records = traceRecordMapper.findByChaosColor(chaosColor);
        return buildTraceResponse(records, null, chaosColor);
    }

    private Map<String, Object> buildTraceResponse(List<TraceRecord> records, String traceId, String chaosColor) {
        Map<String, Object> response = new HashMap<>();
        response.put("traceId", traceId);
        response.put("chaosColor", chaosColor);
        response.put("recordCount", records.size());
        response.put("records", records.stream().map(this::convertToMap).collect(Collectors.toList()));

        if (!records.isEmpty()) {
            TraceRecord first = records.get(0);
            response.put("originColor", first.getChaosColor());
            response.put("totalHops", records.size());
            response.put("servicePath", records.stream()
                    .map(TraceRecord::getServiceName)
                    .collect(Collectors.toList()));
        }

        return response;
    }

    private Map<String, Object> convertToMap(TraceRecord record) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", record.getId());
        map.put("traceId", record.getTraceId());
        map.put("chaosColor", record.getChaosColor());
        map.put("serviceName", record.getServiceName());
        map.put("serviceHop", record.getServiceHop());
        map.put("createdAt", record.getCreatedAt());

        try {
            if (record.getTraceData() != null) {
                Map<String, Object> traceData = objectMapper.readValue(record.getTraceData(), Map.class);
                map.put("serviceCalls", traceData.get("serviceCalls"));
                map.put("databaseOperations", traceData.get("databaseOperations"));
            }
        } catch (Exception e) {
            log.warn("Failed to parse trace data", e);
        }

        return map;
    }
}
