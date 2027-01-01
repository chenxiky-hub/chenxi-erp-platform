package cn.chenxiky.common.events;

import cn.chenxiky.common.web.result.R;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 统一事件消费端点基类（订阅域继承并实现 handle）。
 *
 * <p>端点：POST /api/events/consume（X-Internal-Token 认证）
 * 幂等：eventId 已消费过直接返回成功（避免 at-least-once 重投造成重复处理）。
 *
 * <p>接入（订阅域）：
 * <pre>
 * &#64;RestController
 * class EventsController extends EventConsumerSupport {
 *     EventsController(MyService svc) { super(); this.svc = svc; }
 *     &#64;Override protected String handle(String eventId, String payload) { ... return null; }
 * }
 * </pre>
 */
@RestController
public abstract class EventConsumerSupport {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    @Value("${internal.token:cxky-internal-2026}")
    private String internalToken;

    /** 已消费事件缓存（进程内——重启后靠业务幂等键兜底）。 */
    private final Map<String, Boolean> consumed = new java.util.concurrent.ConcurrentHashMap<>();

    @PostMapping("/api/events/consume")
    public R<Map<String, Object>> consume(@RequestBody Map<String, Object> body,
                                          @RequestHeader(value = "X-Internal-Token", required = false) String token) {
        if (token == null || !token.equals(internalToken)) {
            return R.fail(401, "事件订阅方未授权");
        }
        String eventId = String.valueOf(body.get("eventId"));
        String payload = String.valueOf(body.get("payload") == null ? "{}" : body.get("payload"));
        // 幂等：同一 eventId 只处理一次
        if (consumed.containsKey(eventId)) {
            return R.ok(Map.of("consumed", true, "duplicate", true));
        }
        try {
            String err = handle(eventId, payload);
            if (err != null) {
                return R.fail(501, "消费失败：" + err);
            }
        } catch (Exception e) {
            // 不标记 consumed——总线下次重投
            log.warn("事件消费异常 eventId={} 将由总线重投: {}", eventId, e.getMessage());
            return R.fail(501, "消费异常：" + e.getMessage());
        }
        consumed.put(eventId, true);
        return R.ok(Map.of("consumed", true));
    }

    /**
     * 处理一条事件。返回 null 表示成功；返回错误信息则总线重投。
     * 业务级幂等（如"同订单已建出库单则跳过"）由实现方保证。
     */
    protected abstract String handle(String eventId, String payload);
}
