package cn.chenxiky.common.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 跨域事件总线投递器（通用组件，各业务域引入即用）。
 *
 * <p>设计（方案 8.8 简化版——HTTP 事件总线替代 MQ，生产可换 Kafka/RocketMQ）：
 * <ul>
 *   <li>定时扫本域 outbox 未投递事件（published_at IS NULL）</li>
 *   <li>按 topic 路由表 POST 到订阅域的 /api/events/consume 端点（X-Internal-Token 认证）</li>
 *   <li>投递成功标记 published；失败下次重投（at-least-once，eventId 为下游幂等键）</li>
 *   <li>topic 路由表由 yml 配置（events.routes），格式：topic=完整URL 列表</li>
 * </ul>
 *
 * <p>域接入三步：
 * ① 提供 OutboxPort（查 pending / 标记 published）
 * ② yml 配 events.routes（topic → url）与 internal.token
 * ③ @EnableScheduling
 */
@Component
@ConditionalOnProperty(name = "events.dispatcher.enabled", havingValue = "true", matchIfMissing = false)
public class CrossDomainEventDispatcher {

    private static final Logger log = LoggerFactory.getLogger(CrossDomainEventDispatcher.class);

    /** outbox 数据访问端口（各域实现）。 */
    public interface OutboxPort {
        List<OutboxRecord> listPending(Instant now, int limit);
        int markPublished(String eventId, Instant now);
    }

    /** outbox 记录（各域实体适配成此形状）。 */
    public interface OutboxRecord {
        String eventId();
        String aggregateId();
        String payload();
        Instant occurredAt();
        /** 从 payload 中提取 topic（约定 payload JSON 含 "topic" 字段）。 */
        default String topic() {
            try {
                String p = payload();
                if (p == null) return null;
                int i = p.indexOf("\"topic\"");
                if (i < 0) return null;
                int j = p.indexOf('"', p.indexOf(':', i) + 1);
                int k = p.indexOf('"', j + 1);
                return p.substring(j + 1, k);
            } catch (Exception e) {
                return null;
            }
        }
    }

    private final OutboxPort outbox;
    private final Map<String, List<String>> routes;
    private final String internalToken;
    private final int batchSize;
    private final RestClient client = RestClient.create();

    public CrossDomainEventDispatcher(OutboxPort outbox,
                                      @Value("${events.routes:}") String routesCsv,
                                      @Value("${internal.token:cxky-internal-2026}") String internalToken,
                                      @Value("${events.dispatcher.batch-size:50}") int batchSize) {
        this.outbox = outbox;
        this.routes = parseRoutes(routesCsv);
        this.internalToken = internalToken;
        this.batchSize = batchSize;
    }

    /**
     * 路由表解析：CSV 格式 "topic1=url1,url2;topic2=url3"。
     */
    static Map<String, List<String>> parseRoutes(String csv) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        if (csv == null || csv.isBlank()) return map;
        for (String entry : csv.split(";")) {
            if (!entry.contains("=")) continue;
            String topic = entry.substring(0, entry.indexOf('=')).trim();
            String[] urls = entry.substring(entry.indexOf('=') + 1).split(",");
            List<String> list = new ArrayList<>();
            for (String u : urls) {
                if (!u.isBlank()) list.add(u.trim());
            }
            if (!topic.isEmpty() && !list.isEmpty()) map.put(topic, list);
        }
        return map;
    }

    @Scheduled(fixedDelayString = "${events.dispatcher.fixed-delay-ms:5000}", initialDelay = 3000)
    public void dispatch() {
        var pending = outbox.listPending(Instant.now(), batchSize);
        for (OutboxRecord record : pending) {
            String topic = record.topic();
            List<String> targets = topic == null ? null : routes.get(topic);
            if (targets == null || targets.isEmpty()) {
                // 无订阅者：直接标记为已投递（免堆积）
                outbox.markPublished(record.eventId(), Instant.now());
                continue;
            }
            boolean allOk = true;
            for (String url : targets) {
                try {
                    postEvent(url, record);
                } catch (Exception e) {
                    allOk = false;
                    log.warn("事件投递失败 topic={} eventId={} url={} 将重试: {}",
                            topic, record.eventId(), url, e.getMessage());
                }
            }
            if (allOk) {
                outbox.markPublished(record.eventId(), Instant.now());
            }
        }
    }

    private void postEvent(String url, OutboxRecord record) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("eventId", record.eventId());
        body.put("aggregateId", record.aggregateId());
        body.put("payload", record.payload());
        Map<String, Object> resp = client.post()
                .uri(url)
                .header("X-Internal-Token", internalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);
        if (resp != null && !Integer.valueOf(0).equals(resp.get("code"))) {
            throw new IllegalStateException("订阅方返回错误：" + resp.get("message"));
        }
    }

    /** 统一事件消费端点契约（订阅域 controller 实现此形状）。 */
    public record ConsumedEvent(String eventId, String aggregateId, String payload) {}
}
