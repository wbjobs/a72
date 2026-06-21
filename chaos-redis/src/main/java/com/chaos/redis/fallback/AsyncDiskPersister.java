package com.chaos.redis.fallback;

import com.chaos.common.trace.TraceContext;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class AsyncDiskPersister {

    private static final Logger log = LoggerFactory.getLogger(AsyncDiskPersister.class);

    private static final String FALLBACK_DIR = "chaos-trace-fallback";
    private static final DateTimeFormatter FILE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TIMESTAMP_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final int QUEUE_CAPACITY = 10000;

    private final ObjectMapper objectMapper;
    private final BlockingQueue<LogEntry> logQueue;
    private final ExecutorService writerExecutor;
    private volatile boolean running = true;

    public AsyncDiskPersister() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.logQueue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
        this.writerExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "chaos-disk-persister");
            t.setDaemon(true);
            return t;
        });
        this.writerExecutor.submit(this::consumeLoop);
        ensureFallbackDir();
    }

    public void persistTraceData(String traceId, TraceContext.TraceData traceData) {
        enqueue("TRACE_DATA", traceId, traceData);
    }

    public void persistServiceCall(String traceId, TraceContext.ServiceCall serviceCall) {
        enqueue("SERVICE_CALL", traceId, serviceCall);
    }

    public void persistDatabaseOperation(String traceId, TraceContext.DatabaseOperation dbOp) {
        enqueue("DB_OPERATION", traceId, dbOp);
    }

    public void persistServiceStatus(String traceId, String serviceName, String status, long timestamp) {
        LogEntry entry = new LogEntry();
        entry.type = "SERVICE_STATUS";
        entry.traceId = traceId;
        entry.payload = serviceName + "|" + status + "|" + timestamp;
        entry.timestamp = LocalDateTime.now();
        enqueue(entry);
    }

    public void persistLogSnippet(String traceId, TraceContext.LogSnippet logSnippet) {
        enqueue("LOG_SNIPPET", traceId, logSnippet);
    }

    public void shutdown() {
        running = false;
        writerExecutor.shutdown();
        try {
            writerExecutor.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        flushRemaining();
    }

    private void enqueue(String type, String traceId, Object data) {
        LogEntry entry = new LogEntry();
        entry.type = type;
        entry.traceId = traceId;
        try {
            entry.payload = objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            entry.payload = data.toString();
        }
        entry.timestamp = LocalDateTime.now();
        enqueue(entry);
    }

    private void enqueue(LogEntry entry) {
        if (!logQueue.offer(entry)) {
            log.warn("Disk persister queue full, dropping entry: type={}, traceId={}", entry.type, entry.traceId);
        }
    }

    private void consumeLoop() {
        while (running || !logQueue.isEmpty()) {
            try {
                LogEntry entry = logQueue.poll(1, TimeUnit.SECONDS);
                if (entry != null) {
                    writeToFile(entry);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void writeToFile(LogEntry entry) {
        try {
            String dateStr = entry.timestamp.format(FILE_DATE_FMT);
            Path filePath = Paths.get(FALLBACK_DIR, "trace-" + dateStr + ".log");
            String line = String.format("%s | %-15s | %s | %s%n",
                    entry.timestamp.format(TIMESTAMP_FMT),
                    entry.type,
                    entry.traceId,
                    entry.payload);

            try (BufferedWriter writer = Files.newBufferedWriter(filePath,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                writer.write(line);
            }
        } catch (IOException e) {
            log.error("Failed to write trace fallback log", e);
        }
    }

    private void flushRemaining() {
        LogEntry entry;
        while ((entry = logQueue.poll()) != null) {
            writeToFile(entry);
        }
    }

    private void ensureFallbackDir() {
        try {
            Path dir = Paths.get(FALLBACK_DIR);
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
                log.info("Created fallback directory: {}", dir.toAbsolutePath());
            }
        } catch (IOException e) {
            log.error("Failed to create fallback directory", e);
        }
    }

    private static class LogEntry {
        String type;
        String traceId;
        String payload;
        LocalDateTime timestamp;
    }
}
