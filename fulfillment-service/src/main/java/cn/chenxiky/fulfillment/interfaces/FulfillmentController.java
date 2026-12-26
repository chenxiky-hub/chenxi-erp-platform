package cn.chenxiky.fulfillment.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.fulfillment.application.FulfillmentApplicationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 履约域接口：出库单建单（订单已支付入口）/ 拣货 / 标发 / 取消。
 * 权限：fulfillment:outbound:*。
 */
@RestController
@RequestMapping("/api/fulfillment")
public class FulfillmentController {

    private final FulfillmentApplicationService fulfillmentApp;

    public FulfillmentController(FulfillmentApplicationService fulfillmentApp) {
        this.fulfillmentApp = fulfillmentApp;
    }

    @GetMapping("/outbound/list")
    @PreAuthorize("hasAuthority('PERM_fulfillment:outbound:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String warehouseId,
            @RequestParam(required = false) String keyword) {
        return R.ok(fulfillmentApp.list(pageNum, pageSize, status, warehouseId, keyword));
    }

    @GetMapping("/outbound/{outboundId}")
    @PreAuthorize("hasAuthority('PERM_fulfillment:outbound:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String outboundId) {
        return R.ok(fulfillmentApp.toView(fulfillmentApp.get(outboundId)));
    }

    /** 订单已支付入口：建出库单 + 占用库存（占用失败整单留在 CREATED）。 */
    @PostMapping("/outbound")
    @PreAuthorize("hasAuthority('PERM_fulfillment:outbound:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> lines = (List<Map<String, Object>>) body.get("lines");
        return R.ok(fulfillmentApp.toView(fulfillmentApp.createFromOrder(
                (String) body.get("orderId"),
                (String) body.get("scOrderNo"),
                (String) body.get("shopId"),
                (String) body.get("platform"),
                (String) body.get("warehouseId"),
                lines)));
    }

    /** 开始拣货。 */
    @PostMapping("/outbound/{outboundId}/start-picking")
    @PreAuthorize("hasAuthority('PERM_fulfillment:outbound:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> startPicking(@PathVariable String outboundId) {
        return R.ok(fulfillmentApp.toView(fulfillmentApp.startPicking(outboundId)));
    }

    /** 拣货回填（实拣数量 → 库存出库）。 */
    @PostMapping("/outbound/{outboundId}/pick")
    @PreAuthorize("hasAuthority('PERM_fulfillment:outbound:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> pick(@PathVariable String outboundId,
                                       @RequestBody Map<String, Object> body) {
        return R.ok(fulfillmentApp.toView(fulfillmentApp.pick(outboundId,
                (String) body.get("lineId"),
                Integer.parseInt(String.valueOf(body.get("pickedQty"))))));
    }

    /** 拣货完成。 */
    @PostMapping("/outbound/{outboundId}/complete-picking")
    @PreAuthorize("hasAuthority('PERM_fulfillment:outbound:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> completePicking(@PathVariable String outboundId) {
        return R.ok(fulfillmentApp.toView(fulfillmentApp.completePicking(outboundId)));
    }

    /** 标发（trackingNo 必填——物流域衔接键）。 */
    @PostMapping("/outbound/{outboundId}/ship")
    @PreAuthorize("hasAuthority('PERM_fulfillment:outbound:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> ship(@PathVariable String outboundId,
                                       @RequestBody Map<String, Object> body) {
        return R.ok(fulfillmentApp.toView(fulfillmentApp.ship(outboundId,
                (String) body.get("trackingNo"))));
    }

    /** 取消（释放占用）。 */
    @PostMapping("/outbound/{outboundId}/cancel")
    @PreAuthorize("hasAuthority('PERM_fulfillment:outbound:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> cancel(@PathVariable String outboundId,
                                         @RequestBody(required = false) Map<String, Object> body) {
        String reason = body == null ? "手动取消" : String.valueOf(body.getOrDefault("reason", "手动取消"));
        return R.ok(fulfillmentApp.toView(fulfillmentApp.cancel(outboundId, reason)));
    }
}
