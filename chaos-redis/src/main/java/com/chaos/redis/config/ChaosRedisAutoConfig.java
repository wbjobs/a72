package com.chaos.redis.config;

import com.chaos.redis.fallback.AsyncDiskPersister;
import com.chaos.redis.fallback.LocalMemoryTraceStore;
import com.chaos.redis.store.RedisTraceStore;
import com.chaos.redis.store.TraceStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.StringRedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;

import javax.annotation.PreDestroy;

@Configuration
public class ChaosRedisAutoConfig {

    private static final Logger log = LoggerFactory.getLogger(ChaosRedisAutoConfig.class);

    @Bean
    public LocalMemoryTraceStore localMemoryTraceStore() {
        log.info("Initializing local memory trace store (fallback)");
        return new LocalMemoryTraceStore();
    }

    @Bean
    public AsyncDiskPersister asyncDiskPersister() {
        log.info("Initializing async disk persister");
        return new AsyncDiskPersister();
    }

    @Bean
    @ConditionalOnProperty(name = "chaos.trace.redis.enabled", havingValue = "true", matchIfMissing = true)
    public TraceStore redisTraceStore(StringRedisTemplate redisTemplate,
                                      LocalMemoryTraceStore fallback,
                                      AsyncDiskPersister diskPersister) {
        log.info("Initializing Redis trace store with local memory fallback");
        return new RedisTraceStore(redisTemplate, fallback, diskPersister);
    }

    @Bean
    @ConditionalOnProperty(name = "chaos.trace.redis.enabled", havingValue = "false")
    public TraceStore localOnlyTraceStore(LocalMemoryTraceStore fallback,
                                          AsyncDiskPersister diskPersister) {
        log.info("Redis disabled, using local memory trace store with disk persistence");
        return fallback;
    }

    @Bean
    @ConditionalOnMissingBean(TraceStore.class)
    public TraceStore defaultTraceStore(LocalMemoryTraceStore fallback,
                                        AsyncDiskPersister diskPersister) {
        log.warn("No TraceStore bean found, defaulting to local memory with disk persistence");
        return fallback;
    }

    @PreDestroy
    public void cleanup() {
        log.info("Shutting down async disk persister");
    }
}
