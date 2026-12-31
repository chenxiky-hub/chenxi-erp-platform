package cn.chenxiky.logistics.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.logistics.application.LogisticsApplicationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 物流域接口：接单 / 面单 / 轨迹回调 / 异常 / 运费三段。
 * 权限：logistics:shipment:*。
 */
@RestController
@RequestMapping("/api/logistics")
public class LogisticsController {

    private final LogisticsApplicationService logisticsApp;
    private final String internalSecret;

    public LogisticsController(LogisticsApplicationService logisticsApp,
                               @Value("${internal.token:cxky-internal-2026}") String internalSecret) {
        this.logisticsApp = logisticsApp;
        this.internalSecret = internalSecret;
    }

    @GetMapping("/shipment/list")
    @PreAuthorize("hasAuthority('PERM_logistics:shipment:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String carrierCode,
            @RequestParam(required = false) String keyword) {
        return R.ok(logisticsApp.list(pageNum, pageSize, status, carrierCode, keyword));
    }

    @GetMapping("/shipment/{shipmentId}")
    @PreAuthorize("hasAuthority('PERM_logistics:shipment:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String shipmentId) {
        return R.ok(logisticsApp.toView(logisticsApp.get(shipmentId)));
    }

    @GetMapping("/shipment/tracking/{trackingNo}")
    @PreAuthorize("hasAuthority('PERM_logistics:shipment:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> getByTracking(@PathVariable String trackingNo) {
        return R.ok(logisticsApp.toView(logisticsApp.getByTrackingNo(trackingNo)));
    }

    /** 轨迹时间线。 */
    @GetMapping("/shipment/tracking/{trackingNo}/timeline")
    @PreAuthorize("hasAuthority('PERM_logistics:shipment:list') or hasAuthority('ROLE_ADMIN')")
    public R<List<Map<String, Object>>> timeline(@PathVariable String trackingNo) {
        return R.ok(logisticsApp.timeline(trackingNo));
    }

    /** 消费履约域已出库事件建运单（X-Internal-Token 服务间调用）。 */
    @PostMapping("/shipment/from-shipped")
    public R<Map<String, Object>> fromShipped(@RequestBody Map<String, Object> body,
                                              @RequestHeader(value = "X-Internal-Token", required = false) String token) {
        if (token == null || !token.equals(internalSecret)) {
            return R.fail(401, "内部调用未授权");
        }
        return R.ok(logisticsApp.toView(logisticsApp.createFromShipped(
                (String) body.get("outboundNo"),
                (String) body.get("trackingNo"),
                (String) body.get("scOrderNo"),
                (String) body.get("warehouseId"),
                (String) body.get("destinationCountry"),
                (String) body.get("carrierCode"),
                (String) body.get("shipMode"),
                (String) body.get("remark"))));
    }

    /** 出面单。 */
    @PostMapping("/shipment/{shipmentId}/label")
    @PreAuthorize("hasAuthority('PERM_logistics:shipment:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> label(@PathVariable String shipmentId,
                                        @RequestBody Map<String, Object> body) {
        return R.ok(logisticsApp.toView(logisticsApp.label(shipmentId,
                (String) body.get("labelUrl"))));
    }

    /** 承运商轨迹回调（trackingNo 定位）。 */
    @PostMapping("/shipment/track/{trackingNo}")
    @PreAuthorize("hasAuthority('PERM_logistics:shipment:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> track(@PathVariable String trackingNo,
                                        @RequestBody Map<String, Object> body) {
        return R.ok(logisticsApp.toView(logisticsApp.track(trackingNo,
                (String) body.get("nodeStatus"),
                (String) body.get("nodeDesc"),
                (String) body.get("location"),
                (String) body.get("occurredAt"))));
    }

    /** 手工标异常。 */
    @PostMapping("/shipment/{shipmentId}/exception")
    @PreAuthorize("hasAuthority('PERM_logistics:shipment:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> markException(@PathVariable String shipmentId,
                                                @RequestBody Map<String, Object> body) {
        return R.ok(logisticsApp.toView(logisticsApp.markException(shipmentId,
                (String) body.get("code"),
                (String) body.get("desc"))));
    }

    /** 录预估运费。 */
    @PostMapping("/shipment/{shipmentId}/fee/estimated")
    @PreAuthorize("hasAuthority('PERM_logistics:shipment:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> setEstimatedFee(@PathVariable String shipmentId,
                                                  @RequestBody Map<String, Object> body) {
        return R.ok(logisticsApp.toView(logisticsApp.setEstimatedFee(shipmentId,
                new BigDecimal(String.valueOf(body.get("amount"))))));
    }

    /** 录实际运费。 */
    @PostMapping("/shipment/{shipmentId}/fee/actual")
    @PreAuthorize("hasAuthority('PERM_logistics:shipment:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> setActualFee(@PathVariable String shipmentId,
                                               @RequestBody Map<String, Object> body) {
        return R.ok(logisticsApp.toView(logisticsApp.setActualFee(shipmentId,
                new BigDecimal(String.valueOf(body.get("amount"))))));
    }

    /** 对账（差异自动计算 + 发费用已对账事件）。 */
    @PostMapping("/shipment/{shipmentId}/fee/reconcile")
    @PreAuthorize("hasAuthority('PERM_logistics:shipment:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> reconcile(@PathVariable String shipmentId,
                                            @RequestBody Map<String, Object> body) {
        return R.ok(logisticsApp.toView(logisticsApp.reconcile(shipmentId,
                new BigDecimal(String.valueOf(body.get("amount"))),
                (String) body.get("source"))));
    }
}
