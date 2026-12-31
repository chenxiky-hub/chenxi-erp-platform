package cn.chenxiky.finance.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.finance.domain.model.DiffType;
import cn.chenxiky.finance.domain.model.Payment;
import cn.chenxiky.finance.domain.model.PaymentStatus;
import cn.chenxiky.finance.domain.model.Reconciliation;
import cn.chenxiky.finance.domain.model.ReconStatus;
import cn.chenxiky.finance.domain.repository.FinanceRepository;
import cn.chenxiky.finance.infrastructure.client.CrossDomainClient;
import cn.chenxiky.finance.infrastructure.persistence.PlatformBillEntity;
import cn.chenxiky.finance.infrastructure.persistence.PlatformBillMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 财务应用服务：平台账单接入 → scOrderNo 三单核对（跨域拉数）→ 差异归类 → 付款。
 * OMS 算预估毛利、FMS（本域）算实际——账单为准（方案口径）。
 */
@Service
public class FinanceApplicationService {

    private final FinanceRepository repository;
    private final PlatformBillMapper billMapper;
    private final CrossDomainClient crossDomainClient;
    private final BigDecimal tolerance;

    public FinanceApplicationService(FinanceRepository repository,
                                     PlatformBillMapper billMapper,
                                     CrossDomainClient crossDomainClient,
                                     @Value("${finance.reconcile.tolerance:0.01}") BigDecimal tolerance) {
        this.repository = repository;
        this.billMapper = billMapper;
        this.crossDomainClient = crossDomainClient;
        this.tolerance = tolerance;
    }

    // ===== 平台账单接入 =====

    /**
     * 多平台账单接入：净结算自动计算（gross - 各项扣减）。
     * 幂等：同 platform + scOrderNo + rawRef 已存在直接返回。
     */
    @Transactional
    public Map<String, Object> ingestBill(String platform, String scOrderNo, String shopId,
                                          BigDecimal grossAmount, BigDecimal commission,
                                          BigDecimal adsFee, BigDecimal fbaFee, BigDecimal storageFee,
                                          BigDecimal refundAmount, BigDecimal taxFee,
                                          String currency, String billPeriod, String rawRef) {
        if (platform == null || scOrderNo == null || grossAmount == null) {
            throw new BizException(400, "platform / scOrderNo / grossAmount 必填");
        }
        PlatformBillEntity existing = billMapper.selectOne(Wrappers.<PlatformBillEntity>lambdaQuery()
                .eq(PlatformBillEntity::getPlatform, platform)
                .eq(PlatformBillEntity::getScOrderNo, scOrderNo)
                .eq(rawRef != null, PlatformBillEntity::getRawRef, rawRef));
        if (existing != null) {
            return billView(existing);  // 幂等
        }
        BigDecimal c = commission == null ? BigDecimal.ZERO : commission;
        BigDecimal a = adsFee == null ? BigDecimal.ZERO : adsFee;
        BigDecimal f = fbaFee == null ? BigDecimal.ZERO : fbaFee;
        BigDecimal st = storageFee == null ? BigDecimal.ZERO : storageFee;
        BigDecimal rf = refundAmount == null ? BigDecimal.ZERO : refundAmount;
        BigDecimal tx = taxFee == null ? BigDecimal.ZERO : taxFee;
        BigDecimal net = grossAmount
                .subtract(c).subtract(a).subtract(f).subtract(st).subtract(rf).subtract(tx)
                .setScale(2, RoundingMode.HALF_UP);

        PlatformBillEntity bill = new PlatformBillEntity();
        bill.setBillId("bill-" + UUID.randomUUID());
        bill.setPlatform(platform);
        bill.setScOrderNo(scOrderNo);
        bill.setShopId(shopId);
        bill.setGrossAmount(grossAmount);
        bill.setCommission(c);
        bill.setAdsFee(a);
        bill.setFbaFee(f);
        bill.setStorageFee(st);
        bill.setRefundAmount(rf);
        bill.setTaxFee(tx);
        bill.setNetAmount(net);
        bill.setCurrency(currency == null ? "USD" : currency);
        bill.setBillPeriod(billPeriod == null
                ? LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM")) : billPeriod);
        bill.setRawRef(rawRef);
        bill.setReceivedAt(LocalDateTime.now(ZoneOffset.UTC));
        billMapper.insert(bill);
        return billView(bill);
    }

    // ===== 三单核对（核心用例）=====

    /**
     * 按 scOrderNo 三单核对：
     * ① 交易域拉订单总额 ② 本域账单净结算 ③ 物流域按 trackingNo 拉实际运费。
     * 幂等：已核对过的单返回已有结果。
     */
    @Transactional
    public Map<String, Object> reconcile(String scOrderNo, String platform, String trackingNo) {
        // 幂等
        Reconciliation existing = repository.findReconByScOrderNo(scOrderNo, platform).orElse(null);
        if (existing != null && existing.getReconStatus() != null) {
            return reconView(existing);
        }
        // ① 账单（本域）
        PlatformBillEntity bill = billMapper.selectOne(Wrappers.<PlatformBillEntity>lambdaQuery()
                .eq(PlatformBillEntity::getPlatform, platform)
                .eq(PlatformBillEntity::getScOrderNo, scOrderNo)
                .orderByDesc(PlatformBillEntity::getReceivedAt)
                .last("LIMIT 1"));
        BigDecimal billNet = bill == null ? null : bill.getNetAmount();
        // ② 订单（交易域跨域拉）
        BigDecimal orderAmount = crossDomainClient.fetchOrderAmount(scOrderNo);
        // ③ 物流费（物流域跨域拉）
        BigDecimal logisticsFee = trackingNo == null || trackingNo.isBlank()
                ? null : crossDomainClient.fetchLogisticsFee(trackingNo);

        Reconciliation recon = new Reconciliation("rc-" + UUID.randomUUID(), scOrderNo, platform,
                orderAmount, billNet, logisticsFee, bill == null ? "USD" : bill.getCurrency(),
                tolerance);
        recon.reconcile();
        repository.saveRecon(recon);
        return reconView(recon);
    }

    // ===== 付款 =====

    @Transactional
    public Map<String, Object> createPayment(String payeeType, String payeeCode, String refType,
                                             String refNo, BigDecimal amount, String currency,
                                             String remark) {
        if (refNo != null && !refNo.isBlank()) {
            if (repository.findPaymentByRef(refType, refNo).isPresent()) {
                throw new BizException(409, "该单据已有付款单（幂等）：ref=" + refType + ":" + refNo);
            }
        }
        String paymentId = "pay-" + UUID.randomUUID();
        Payment payment = new Payment(paymentId, nextPaymentNo(), payeeType, payeeCode,
                refType, refNo, amount, currency, remark);
        repository.savePayment(payment);
        return payView(payment);
    }

    @Transactional
    public Map<String, Object> submitPayment(String paymentId) {
        Payment payment = getPayment(paymentId);
        try {
            payment.submit();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        repository.savePayment(payment);
        // TODO: 接公共审批域 PAYMENT 链（财务主管+总监双级）——与 PO/REQUISITION 同模式
        return payView(payment);
    }

    @Transactional
    public Map<String, Object> approvePayment(String paymentId) {
        Payment payment = getPayment(paymentId);
        try {
            payment.approve();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return payView(repository.savePayment(payment));
    }

    @Transactional
    public Map<String, Object> payPayment(String paymentId) {
        Payment payment = getPayment(paymentId);
        try {
            payment.pay();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return payView(repository.savePayment(payment));
    }

    private Payment getPayment(String paymentId) {
        return repository.findPaymentById(paymentId)
                .orElseThrow(() -> new BizException(404, "付款单不存在：" + paymentId));
    }

    // ===== 查询 =====

    public Map<String, Object> listRecon(int pageNum, int pageSize, Integer reconStatus,
                                         String platform, String keyword) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<Reconciliation> rows = repository.findReconPage((num - 1) * size, size,
                reconStatus, platform, keyword);
        long total = repository.countRecon(reconStatus, platform, keyword);
        return Map.of("rows", rows.stream().map(this::reconView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    public Map<String, Object> listPayment(int pageNum, int pageSize, String status, String payeeType) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        PaymentStatus st = status == null || status.isBlank() ? null : PaymentStatus.of(status);
        List<Payment> rows = repository.findPaymentPage((num - 1) * size, size, st, payeeType);
        long total = repository.countPayment(st, payeeType);
        return Map.of("rows", rows.stream().map(this::payView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    private String nextPaymentNo() {
        return "PAY" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + String.format("%06d", Math.abs(System.nanoTime() % 1_000_000));
    }

    public Map<String, Object> billView(PlatformBillEntity b) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("billId", b.getBillId());
        v.put("platform", b.getPlatform());
        v.put("scOrderNo", b.getScOrderNo());
        v.put("grossAmount", b.getGrossAmount());
        v.put("commission", b.getCommission());
        v.put("adsFee", b.getAdsFee());
        v.put("fbaFee", b.getFbaFee());
        v.put("storageFee", b.getStorageFee());
        v.put("refundAmount", b.getRefundAmount());
        v.put("taxFee", b.getTaxFee());
        v.put("netAmount", b.getNetAmount());
        v.put("currency", b.getCurrency());
        v.put("billPeriod", b.getBillPeriod());
        return v;
    }

    public Map<String, Object> reconView(Reconciliation r) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("reconId", r.getReconId());
        v.put("scOrderNo", r.getScOrderNo());
        v.put("platform", r.getPlatform());
        v.put("orderAmount", r.getOrderAmount());
        v.put("billNet", r.getBillNet());
        v.put("logisticsFee", r.getLogisticsFee());
        v.put("grossProfit", r.getGrossProfit());
        v.put("reconStatus", r.getReconStatus() == null ? null : r.getReconStatus().code());
        v.put("reconStatusLabel", r.getReconStatus() == null ? null
                : (r.getReconStatus() == ReconStatus.MATCHED ? "一致" : "不一致"));
        v.put("diffType", r.getDiffType() == null ? null : r.getDiffType().name());
        v.put("diffTypeLabel", r.getDiffType() == null ? null : r.getDiffType().label());
        v.put("diffAmount", r.getDiffAmount());
        v.put("diffDetail", r.getDiffDetail());
        return v;
    }

    public Map<String, Object> payView(Payment p) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("paymentId", p.getPaymentId());
        v.put("paymentNo", p.getPaymentNo());
        v.put("payeeType", p.getPayeeType());
        v.put("payeeCode", p.getPayeeCode());
        v.put("refType", p.getRefType());
        v.put("refNo", p.getRefNo());
        v.put("amount", p.getAmount());
        v.put("currency", p.getCurrency());
        v.put("status", p.getStatus().name());
        v.put("remark", p.getRemark());
        return v;
    }
}
