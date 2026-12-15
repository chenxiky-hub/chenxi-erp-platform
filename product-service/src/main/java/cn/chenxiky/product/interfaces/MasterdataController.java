package cn.chenxiky.product.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.product.masterdata.MasterdataApplicationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 主数据接口：店铺 / 平台映射 / 币种。
 * 权限：product:masterdata:*（复用商品域权限段）。
 */
@RestController
@RequestMapping("/api/masterdata")
public class MasterdataController {

    private final MasterdataApplicationService mdApp;

    public MasterdataController(MasterdataApplicationService mdApp) {
        this.mdApp = mdApp;
    }

    // ===== 店铺 =====

    @GetMapping("/shops")
    @PreAuthorize("hasAuthority('PERM_product:goods:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> listShops(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) String keyword) {
        return R.ok(mdApp.listShops(pageNum, pageSize, platform, keyword));
    }

    @PostMapping("/shops")
    @PreAuthorize("hasAuthority('PERM_product:goods:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> createShop(@RequestBody Map<String, String> body) {
        cn.chenxiky.product.infrastructure.persistence.ShopEntity e = mdApp.createShop(
                body.get("shopCode"), body.get("shopName"), body.get("platform"),
                body.get("site"), body.get("currency"), body.get("remark"));
        java.util.Map<String, Object> v = new java.util.LinkedHashMap<>();
        v.put("shopId", e.getShopId());
        v.put("shopCode", e.getShopCode());
        v.put("shopName", e.getShopName());
        v.put("platform", e.getPlatform());
        v.put("currency", e.getCurrency());
        v.put("status", e.getStatus());
        return R.ok(v);
    }

    @PostMapping("/shops/{shopId}/status")
    @PreAuthorize("hasAuthority('PERM_product:goods:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Void> updateShopStatus(@PathVariable String shopId,
                                    @RequestBody Map<String, String> body) {
        mdApp.updateShopStatus(shopId, body.get("status"));
        return R.ok(null);
    }

    // ===== 平台映射 =====

    @GetMapping("/mappings")
    @PreAuthorize("hasAuthority('PERM_product:goods:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> listMappings(
            @RequestParam(required = false) String mapType,
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) String keyword) {
        return R.ok(mdApp.listMappings(mapType, platform, keyword));
    }

    /** 翻译：内部码 → 外部码。 */
    @GetMapping("/mappings/translate")
    @PreAuthorize("hasAuthority('PERM_product:goods:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> translate(
            @RequestParam String mapType, @RequestParam String platform,
            @RequestParam String internalKey, @RequestParam(defaultValue = "false") boolean reverse) {
        String result = reverse
                ? mdApp.toInternal(mapType, platform, internalKey)
                : mdApp.toExternal(mapType, platform, internalKey);
        return R.ok(Map.of("value", result == null ? "" : result));
    }

    @PostMapping("/mappings")
    @PreAuthorize("hasAuthority('PERM_product:goods:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> upsertMapping(@RequestBody Map<String, String> body) {
        return R.ok(Map.of("mappingId", mdApp.upsertMapping(
                body.get("mapType"), body.get("platform"),
                body.get("internalKey"), body.get("externalKey"),
                body.get("extJson")).getMappingId()));
    }

    // ===== 币种 =====

    @GetMapping("/currencies")
    @PreAuthorize("hasAuthority('PERM_product:goods:list') or hasAuthority('ROLE_ADMIN')")
    public R<java.util.List<java.util.Map<String, Object>>> listCurrencies() {
        return R.ok(mdApp.listCurrencies());
    }
}
