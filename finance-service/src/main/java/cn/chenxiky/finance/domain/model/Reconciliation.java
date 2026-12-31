package cn.chenxiky.finance.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.finance.domain.event.ReconciliationDoneEvent;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Reconciliation 对账单聚合根：按 scOrderNo 三单核对（方案核心流程）。
 *
 * <p>三单：① 订单总额（交易域）② 平台净结算（账单）③ 物流实际运费（物流域）。
 *
 * <p>聚合不变式：
 * <ul>
 *   <li>scOrderNo + platform 唯一（一个订单一平台一张对账单）</li>
 *   <li>实际毛利 = 平台净结算 − 物流运费（费缺失时毛利暂不计，diff=FEE_MISSING）</li>
 *   <li>金额比对带容差（|账单−订单| ≤ tolerance 视为一致）</li>
 *   <li>核对完成发 ReconciliationDoneEvent（一致/不一致都发——BI 要两边数）</li>
 * </ul>
 */
public class Reconciliation extends AggregateRoot<String> {

    private final String reconId;
    private final String scOrderNo;      // 对账主键
    private final String platform;
    private final BigDecimal orderAmount;   // ① 订单总额（可 null=订单缺失）
    private final BigDecimal billNet;       // ② 平台净结算（可 null=账单缺失）
    private final BigDecimal logisticsFee;  // ③ 物流实际运费（可 null=费缺失）
    private final String currency;
    private final BigDecimal tolerance;
    private ReconStatus reconStatus;
    private DiffType diffType;
    private BigDecimal diffAmount;
    private String diffDetail;
    private BigDecimal grossProfit;
    private Instant reconAt;

    public Reconciliation(String reconId, String scOrderNo, String platform,
                          BigDecimal orderAmount, BigDecimal billNet, BigDecimal logisticsFee,
                          String currency, BigDecimal tolerance) {
        if (scOrderNo == null || scOrderNo.isBlank()) throw new IllegalArgumentException("scOrderNo 不能为空");
        if (platform == null || platform.isBlank()) throw new IllegalArgumentException("平台不能为空");
        this.reconId = reconId;
        this.scOrderNo = scOrderNo;
        this.platform = platform;
        this.orderAmount = orderAmount;
        this.billNet = billNet;
        this.logisticsFee = logisticsFee;
        this.currency = currency == null ? "USD" : currency;
        this.tolerance = tolerance == null ? BigDecimal.ZERO : tolerance;
    }

    @Override
    public String id() { return reconId; }

    /** 执行三单核对（构造后调用，幂等只算一次）。 */
    public void reconcile() {
        if (reconStatus != null) {
            throw new IllegalStateException("对账已完成，不可重算（scOrderNo=" + scOrderNo + "）");
        }
        this.reconAt = Instant.now();
        // ① 缺单判定
        if (orderAmount == null && billNet == null) {
            finish(ReconStatus.MISMATCHED, DiffType.ORDER_MISSING, BigDecimal.ZERO,
                    "订单与账单均缺失（数据异常）");
            return;
        }
        if (orderAmount == null) {
            finish(ReconStatus.MISMATCHED, DiffType.ORDER_MISSING, billNet,
                    "交易域查无此单，账单净额 " + billNet);
            return;
        }
        if (billNet == null) {
            finish(ReconStatus.MISMATCHED, DiffType.BILL_MISSING, orderAmount,
                    "平台账单缺失，订单总额 " + orderAmount);
            return;
        }
        // ② 金额比对（容差内一致）
        BigDecimal diff = billNet.subtract(orderAmount).abs();
        if (diff.compareTo(tolerance) > 0) {
            finish(ReconStatus.MISMATCHED, DiffType.AMOUNT_MISMATCH,
                    billNet.subtract(orderAmount),
                    String.format("订单 %s vs 账单 %s，差 %s", orderAmount, billNet,
                            billNet.subtract(orderAmount)));
            return;
        }
        // ③ 物流费缺失（金额一致但无运费——毛利无法计算）
        if (logisticsFee == null) {
            finish(ReconStatus.MISMATCHED, DiffType.FEE_MISSING, null,
                    "物流域无实际运费（未对账或未承运），毛利暂不计");
            return;
        }
        // ④ 全一致：算实际毛利 = 账单净结算 − 物流运费
        this.grossProfit = billNet.subtract(logisticsFee);
        finish(ReconStatus.MATCHED, null, BigDecimal.ZERO, "三单一致，实际毛利 " + grossProfit);
    }

    private void finish(ReconStatus status, DiffType type, BigDecimal diff, String detail) {
        this.reconStatus = status;
        this.diffType = type;
        this.diffAmount = diff;
        this.diffDetail = detail;
        registerEvent(new ReconciliationDoneEvent(DomainEvent.meta(), scOrderNo, platform,
                status.code(), type == null ? null : type.name(), diff, grossProfit,
                currency, Instant.now()));
    }

    // ===== getters =====
    public String getReconId() { return reconId; }
    public String getScOrderNo() { return scOrderNo; }
    public String getPlatform() { return platform; }
    public BigDecimal getOrderAmount() { return orderAmount; }
    public BigDecimal getBillNet() { return billNet; }
    public BigDecimal getLogisticsFee() { return logisticsFee; }
    public String getCurrency() { return currency; }
    public ReconStatus getReconStatus() { return reconStatus; }
    public DiffType getDiffType() { return diffType; }
    public BigDecimal getDiffAmount() { return diffAmount; }
    public String getDiffDetail() { return diffDetail; }
    public BigDecimal getGrossProfit() { return grossProfit; }
    public Instant getReconAt() { return reconAt; }

    // ===== 仓储重建 =====
    public void loadResult(ReconStatus status, DiffType type, BigDecimal diff,
                           String detail, BigDecimal profit, Instant at) {
        this.reconStatus = status;
        this.diffType = type;
        this.diffAmount = diff;
        this.diffDetail = detail;
        this.grossProfit = profit;
        this.reconAt = at;
    }
}
