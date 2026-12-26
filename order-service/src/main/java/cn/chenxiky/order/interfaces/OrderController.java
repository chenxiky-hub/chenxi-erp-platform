package cn.chenxiky.order.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.order.application.OrderApplicationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 交易域接口：订单接入 / 清洗修复 / 状态流转。
 * 权限：order:order:*。
 */
@RestController
@RequestMapping("/api/order")
public class OrderController {

    private final OrderApplicationService orderApp;

    public OrderController(OrderApplicationService orderApp) {
        this.orderApp = orderApp;
    }

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('PERM_order:order:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) String cleanStatus,
            @RequestParam(required = false) String keyword) {
        return R.ok(orderApp.list(pageNum, pageSize, status, platform, cleanStatus, keyword));
    }

    @GetMapping("/{orderId}")
    @PreAuthorize("hasAuthority('PERM_order:order:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String orderId) {
        return R.ok(orderApp.toView(orderApp.get(orderId)));
    }

    /** 平台订单接入（原始报文 → 清洗 → 主表）。同平台单号幂等。 */
    @PostMapping("/ingest")
    @PreAuthorize("hasAuthority('PERM_order:order:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> ingest(@RequestBody Map<String, Object> body) {
        return R.ok(orderApp.toView(orderApp.ingest(body)));
    }

    /** 人工修复脏单。 */
    @PostMapping("/{orderId}/fix")
    @PreAuthorize("hasAuthority('PERM_order:order:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> fix(@PathVariable String orderId) {
        return R.ok(orderApp.toView(orderApp.fix(orderId)));
    }

    /** 支付确认（发布已支付事件）。 */
    @PostMapping("/{orderId}/pay")
    @PreAuthorize("hasAuthority('PERM_order:order:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> pay(@PathVariable String orderId) {
        return R.ok(orderApp.toView(orderApp.pay(orderId)));
    }

    /** 取消。 */
    @PostMapping("/{orderId}/cancel")
    @PreAuthorize("hasAuthority('PERM_order:order:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> cancel(@PathVariable String orderId,
                                         @RequestBody(required = false) Map<String, Object> body) {
        String reason = body == null ? "手动取消" : String.valueOf(body.getOrDefault("reason", "手动取消"));
        return R.ok(orderApp.toView(orderApp.cancel(orderId, reason)));
    }
}
