package cn.chenxiky.finance.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.finance.application.FinanceApplicationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 财务域接口：账单接入 / 三单核对 / 对账结果 / 付款。
 * 权限：finance:*。
 */
@RestController
@RequestMapping("/api/finance")
public class FinanceController {

    private final FinanceApplicationService financeApp;

    public FinanceController(FinanceApplicationService financeApp) {
        this.financeApp = financeApp;
    }

    // ===== 账单接入 =====

    @PostMapping("/bill/ingest")
    @PreAuthorize("hasAuthority('PERM_finance:bill:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> ingestBill(@RequestBody Map<String, Object> body) {
        return R.ok(financeApp.ingestBill(
                (String) body.get("platform"),
                (String) body.get("scOrderNo"),
                (String) body.get("shopId"),
                dec(body, "grossAmount"),
                dec(body, "commission"),
                dec(body, "adsFee"),
                dec(body, "fbaFee"),
                dec(body, "storageFee"),
                dec(body, "refundAmount"),
                dec(body, "taxFee"),
                (String) body.get("currency"),
                (String) body.get("billPeriod"),
                (String) body.get("rawRef")));
    }

    // ===== 三单核对 =====

    /** 按 scOrderNo 三单核对（跨域拉订单/物流费）。 */
    @PostMapping("/reconcile")
    @PreAuthorize("hasAuthority('PERM_finance:recon:run') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> reconcile(@RequestBody Map<String, Object> body) {
        return R.ok(financeApp.reconcile(
                (String) body.get("scOrderNo"),
                (String) body.get("platform"),
                (String) body.get("trackingNo")));
    }

    @GetMapping("/recon/list")
    @PreAuthorize("hasAuthority('PERM_finance:recon:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> listRecon(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) Integer reconStatus,
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) String keyword) {
        return R.ok(financeApp.listRecon(pageNum, pageSize, reconStatus, platform, keyword));
    }

    // ===== 付款 =====

    @PostMapping("/payment")
    @PreAuthorize("hasAuthority('PERM_finance:payment:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> createPayment(@RequestBody Map<String, Object> body) {
        return R.ok(financeApp.createPayment(
                (String) body.get("payeeType"),
                (String) body.get("payeeCode"),
                (String) body.get("refType"),
                (String) body.get("refNo"),
                dec(body, "amount"),
                (String) body.get("currency"),
                (String) body.get("remark")));
    }

    @PostMapping("/payment/{paymentId}/submit")
    @PreAuthorize("hasAuthority('PERM_finance:payment:submit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> submitPayment(@PathVariable String paymentId) {
        return R.ok(financeApp.submitPayment(paymentId));
    }

    @PostMapping("/payment/{paymentId}/approve")
    @PreAuthorize("hasAuthority('PERM_finance:payment:approve') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> approvePayment(@PathVariable String paymentId) {
        return R.ok(financeApp.approvePayment(paymentId));
    }

    @PostMapping("/payment/{paymentId}/pay")
    @PreAuthorize("hasAuthority('PERM_finance:payment:pay') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> payPayment(@PathVariable String paymentId) {
        return R.ok(financeApp.payPayment(paymentId));
    }

    @GetMapping("/payment/list")
    @PreAuthorize("hasAuthority('PERM_finance:payment:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> listPayment(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String payeeType) {
        return R.ok(financeApp.listPayment(pageNum, pageSize, status, payeeType));
    }

    private static BigDecimal dec(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : new BigDecimal(String.valueOf(v));
    }
}
