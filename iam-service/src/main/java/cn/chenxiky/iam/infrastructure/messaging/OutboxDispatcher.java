package cn.chenxiky.iam.infrastructure.messaging;

import cn.chenxiky.iam.domain.repository.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Outbox 投递器：定时扫未发布事件 → 发布 → 标记已发布。
 * 落实"事件求时效、定时求可靠"：业务事务只写 outbox，投递靠定时兜底。
 *
 * <p>当前用 Spring 进程内事件发布（演示）；生产替换为 MQ publisher 即可，
 * 发布成功后再 markPublished，保证 at-least-once；eventId 作为下游幂等键。
 */
@Component
@ConditionalOnProperty(name = "outbox.dispatcher.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);

    private final OutboxRepository outboxRepository;
    private final ApplicationEventPublisher publisher;
    private final int batchSize;

    public OutboxDispatcher(OutboxRepository outboxRepository,
                            ApplicationEventPublisher publisher,
                            @Value("${outbox.dispatcher.batch-size:50}") int batchSize) {
        this.outboxRepository = outboxRepository;
        this.publisher = publisher;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${outbox.dispatcher.fixed-delay-ms:5000}", initialDelay = 3000)
    public void dispatch() {
        var pending = outboxRepository.listPending(Instant.now(), batchSize);
        for (var record : pending) {
            try {
                // 演示：发布一个携带 eventId 的进程内事件；真实场景这里是 MQ send。
                publisher.publishEvent(new OutboxDispatchedEvent(
                        record.eventId(), record.aggregateId(), record.payload()));
                outboxRepository.markPublished(record.eventId(), Instant.now());
            } catch (Exception e) {
                // 单条失败不影响批次；下次定时重投（幂等键 eventId）
                log.warn("outbox dispatch failed, eventId={}, will retry: {}", record.eventId(), e.getMessage());
            }
        }
    }

    /** 投递事件（供领域事件消费者监听，也是替换 MQ 的接缝）。 */
    public record OutboxDispatchedEvent(String eventId, String aggregateId, String payload) {}
}
