package cn.chenxiky.procurement.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.procurement.application.PrApplicationService;
import cn.chenxiky.procurement.domain.model.PurchaseOrder;
import cn.chenxiky.procurement.domain.model.PurchaseRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 请购单（PR）接口：跟单工作台。
 * 链路：PR(待跟单) → 补价/核供应商 → 确认 → 下推（按供应商拆 PO 带价格）。
 */
@RestController
@RequestMapping("/api/pr")
public class PrController {

    private final PrApplicationService prApp;

    public PrController(PrApplicationService prApp) {
        this.prApp = prApp;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_procurement:po:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return R.ok(prApp.list(pageNum, pageSize, status, keyword));
    }

    @GetMapping("/{prId}")
    @PreAuthorize("hasAuthority('PERM_procurement:po:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String prId) {
        return R.ok(prApp.toView(prApp.get(prId)));
    }

    /** 跟单补价/改供应商（按行）。 */
    @PostMapping("/{prId}/lines/{lineId}/price")
    @PreAuthorize("hasAuthority('PERM_procurement:po:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> priceLine(@PathVariable String prId, @PathVariable String lineId,
                                            @RequestBody Map<String, Object> body) {
        BigDecimal unitPrice = body.get("unitPrice") == null ? null
                : new BigDecimal(String.valueOf(body.get("unitPrice")));
        String supplierId = body.get("supplierId") == null ? null : String.valueOf(body.get("supplierId"));
        return R.ok(prApp.toView(prApp.confirmLine(prId, lineId, unitPrice, supplierId)));
    }

    /** 批量补价（跟单表格一次提交）。 */
    @PostMapping("/{prId}/lines/price-batch")
    @PreAuthorize("hasAuthority('PERM_procurement:po:edit') or hasAuthority('ROLE_ADMIN')")
    @SuppressWarnings("unchecked")
    public R<Map<String, Object>> priceBatch(@PathVariable String prId,
                                             @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updates = (List<Map<String, Object>>) body.get("lines");
        return R.ok(prApp.toView(prApp.confirmLines(prId, updates)));
    }

    /** 跟单整体确认（全部行已补价）。 */
    @PostMapping("/{prId}/confirm")
    @PreAuthorize("hasAuthority('PERM_procurement:po:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> confirm(@PathVariable String prId) {
        return R.ok(prApp.toView(prApp.confirm(prId)));
    }

    @PostMapping("/{prId}/cancel")
    @PreAuthorize("hasAuthority('PERM_procurement:po:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> cancel(@PathVariable String prId) {
        return R.ok(prApp.toView(prApp.cancel(prId)));
    }

    /**
     * 下推 PR：按供应商拆 PO（带跟单确认价格，SUBMITTED 进入审批）。
     * 返回 {pr: PR 终态, pos: 创建的 PO 列表}。
     */
    @PostMapping("/{prId}/issue")
    @PreAuthorize("hasAuthority('PERM_procurement:po:issue') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> issue(@PathVariable String prId,
                                        @RequestBody(required = false) Map<String, String> body) {
        String currency = body == null ? "CNY" : body.getOrDefault("currency", "CNY");
        List<PurchaseOrder> pos = prApp.issue(prId, currency);
        PurchaseRequest pr = prApp.get(prId);
        return R.ok(Map.of(
                "pr", prApp.toView(pr),
                "pos", pos.stream().map(p -> Map.of(
                        "poId", p.getPoId(),
                        "poNo", p.getPoNo(),
                        "supplierId", p.getSupplierId(),
                        "lineCount", p.getLines().size(),
                        "status", p.getStatus().name())).toList()));
    }
}
