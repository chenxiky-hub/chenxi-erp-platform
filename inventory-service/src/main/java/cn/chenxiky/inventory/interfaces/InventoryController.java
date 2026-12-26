package cn.chenxiky.inventory.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.inventory.application.InventoryApplicationService;
import cn.chenxiky.inventory.domain.model.StockQuota;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 库存接口：四口径变更唯一入口。
 * 权限：inventory:stock:*。
 */
@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryApplicationService inventoryApp;

    public InventoryController(InventoryApplicationService inventoryApp) {
        this.inventoryApp = inventoryApp;
    }

    @GetMapping("/stock")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String skuCode,
            @RequestParam(required = false) String warehouseId) {
        return R.ok(inventoryApp.list(pageNum, pageSize, skuCode, warehouseId));
    }

    @GetMapping("/stock/{itemId}")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String itemId) {
        return R.ok(inventoryApp.toView(inventoryApp.get(itemId)));
    }

    /** 建库存记录（SKU × 仓库）。 */
    @PostMapping("/stock")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        int reorderPoint = Integer.parseInt(String.valueOf(body.getOrDefault("reorderPoint", "0")));
        return R.ok(inventoryApp.toView(inventoryApp.create(
                (String) body.get("skuCode"),
                (String) body.get("warehouseId"),
                reorderPoint,
                (String) body.get("remark"))));
    }

    /** 入库（采购到货/退货）。幂等键 refType:refId。 */
    @PostMapping("/stock/inbound")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> inbound(@RequestBody Map<String, Object> body) {
        return R.ok(inventoryApp.toView(inventoryApp.inbound(
                (String) body.get("skuCode"), (String) body.get("warehouseId"),
                intOf(body, "qty"), (String) body.get("refType"), (String) body.get("refId"),
                (String) body.getOrDefault("operator", "api"))));
    }

    /** 采购下单登记在途。 */
    @PostMapping("/stock/inbound-register")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> registerInbound(@RequestBody Map<String, Object> body) {
        return R.ok(inventoryApp.toView(inventoryApp.registerInbound(
                (String) body.get("skuCode"), (String) body.get("warehouseId"),
                intOf(body, "qty"), (String) body.get("refId"),
                (String) body.getOrDefault("operator", "api"))));
    }

    /** 在途到货。 */
    @PostMapping("/stock/inbound-arrive")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> inboundArrive(@RequestBody Map<String, Object> body) {
        return R.ok(inventoryApp.toView(inventoryApp.inboundArrive(
                (String) body.get("skuCode"), (String) body.get("warehouseId"),
                intOf(body, "qty"), (String) body.get("refType"), (String) body.get("refId"),
                (String) body.getOrDefault("operator", "api"))));
    }

    /** 占用（订单分配）。 */
    @PostMapping("/stock/occupy")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> occupy(@RequestBody Map<String, Object> body) {
        return R.ok(inventoryApp.toView(inventoryApp.occupy(
                (String) body.get("skuCode"), (String) body.get("warehouseId"),
                intOf(body, "qty"), (String) body.get("refType"), (String) body.get("refId"),
                (String) body.getOrDefault("operator", "api"))));
    }

    /** 释放（订单取消）。 */
    @PostMapping("/stock/release")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> release(@RequestBody Map<String, Object> body) {
        return R.ok(inventoryApp.toView(inventoryApp.release(
                (String) body.get("skuCode"), (String) body.get("warehouseId"),
                intOf(body, "qty"), (String) body.get("refType"), (String) body.get("refId"),
                (String) body.getOrDefault("operator", "api"))));
    }

    /** 出库（拣货出库）。 */
    @PostMapping("/stock/outbound")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> outbound(@RequestBody Map<String, Object> body) {
        return R.ok(inventoryApp.toView(inventoryApp.outbound(
                (String) body.get("skuCode"), (String) body.get("warehouseId"),
                intOf(body, "qty"), (String) body.get("refType"), (String) body.get("refId"),
                (String) body.getOrDefault("operator", "api"))));
    }

    /** 锁定（巡检/冻结）。 */
    @PostMapping("/stock/lock")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> lock(@RequestBody Map<String, Object> body) {
        return R.ok(inventoryApp.toView(inventoryApp.lock(
                (String) body.get("skuCode"), (String) body.get("warehouseId"),
                intOf(body, "qty"), (String) body.get("refType"), (String) body.get("refId"),
                (String) body.getOrDefault("operator", "api"))));
    }

    /** 解锁。 */
    @PostMapping("/stock/unlock")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> unlock(@RequestBody Map<String, Object> body) {
        return R.ok(inventoryApp.toView(inventoryApp.unlock(
                (String) body.get("skuCode"), (String) body.get("warehouseId"),
                intOf(body, "qty"), (String) body.get("refType"), (String) body.get("refId"),
                (String) body.getOrDefault("operator", "api"))));
    }

    /** 账实调整（巡检依据）。 */
    @PostMapping("/stock/adjust")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> adjust(@RequestBody Map<String, Object> body) {
        return R.ok(inventoryApp.toView(inventoryApp.adjust(
                (String) body.get("skuCode"), (String) body.get("warehouseId"),
                StockQuota.valueOf((String) body.get("quota")),
                intOf(body, "delta"), (String) body.get("refType"), (String) body.get("refId"),
                (String) body.getOrDefault("operator", "api"))));
    }

    /** 设再订货点。 */
    @PostMapping("/stock/{itemId}/reorder-point")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> setReorderPoint(@PathVariable String itemId,
                                                  @RequestBody Map<String, Object> body) {
        return R.ok(inventoryApp.toView(
                inventoryApp.setReorderPoint(itemId, intOf(body, "reorderPoint"))));
    }

    /** 冻结/解冻。 */
    @PostMapping("/stock/{itemId}/freeze")
    @PreAuthorize("hasAuthority('PERM_inventory:stock:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> freeze(@PathVariable String itemId,
                                         @RequestBody Map<String, Object> body) {
        boolean freeze = Boolean.parseBoolean(String.valueOf(body.getOrDefault("freeze", "true")));
        return R.ok(inventoryApp.toView(inventoryApp.freeze(itemId, freeze)));
    }

    private static int intOf(Map<String, Object> body, String key) {
        return Integer.parseInt(String.valueOf(body.get(key)));
    }
}
