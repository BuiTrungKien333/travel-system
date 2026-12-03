package com.travel.telemetry;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExecutionPublisher {
    private final ExecutionOutbox outbox;
    private final MongoExecutionStore store;

    @Value("${telemetry.publish-enabled:true}")
    private boolean publishEnabled;

    @EventListener(ApplicationReadyEvent.class)
    /** Dựng sẵn schema/index MongoDB lúc khởi động; nếu MongoDB tắt vẫn cho app chạy bình thường. */
    public void initialize() {
        if (!store.enabled()) return;
        try {
            store.collection();
            log.info("AI telemetry MongoDB schema and indexes are ready.");
        } catch (RuntimeException unavailable) {
            log.warn("AI telemetry MongoDB initialization deferred; core remains available.");
        }
    }

    /**
     * Worker chạy nền mỗi 5s để dọn outbox và đồng bộ batch 5 event sang MongoDB.
     */
    @Scheduled(fixedDelayString = "${telemetry.publish-delay-ms:5000}")
    public void tick() {
        if (!publishEnabled || !store.enabled()) return;
        try {
            outbox.maintain();
            for (var event : outbox.claim()) {
                try {
                    store.publish(event.payload());
                    outbox.delivered(event);
                } catch (RuntimeException unavailable) {
                    outbox.retry(event);
                }
            }
        } catch (RuntimeException failure) {
            log.warn("AI telemetry publisher deferred; PostgreSQL draft requests remain independent.");
        }
    }
}
