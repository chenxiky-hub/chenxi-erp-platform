package cn.chenxiky.order.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.order.domain.event.OrderCreatedEvent;
import cn.chenxiky.order.domain.event.OrderPaidEvent;
import cn.chenxiky.order.domain.event.OrderCancelledEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Order 订单聚合根：scOrderNo 是跨系统对账主键（设计方案明确）。
 *
 * <p>聚合不变式：
 * <ul>
 *   <li>至少一行行项；行金额合计 = 总金额</li>
 *   <li>状态机：CREATED → PAID → CANCELLED；PAID 后不可取消（已履约占用）</li>
 *   <li>清洗拒绝（DIRTY）的单不进主流程（不入状态机，只能人工修复）</li>
 *   <li>状态流转发布领域事件：OrderCreatedEvent / OrderPaidEvent / OrderCancelledEvent
 *       → 履约域、库存域、财务域订阅</li>
 * </ul>
 */
public class Order extends AggregateRoot<String> {

    private final String orderId;
    private final String scOrderNo;           // 统一订单号（对账主键）
    private final String platformOrderNo;     // 平台原始单号
    private final String shopId;
    private final String platform;
    private OrderStatus status;
    // 收货人（清洗后标准格式）
    private String buyerName;
    private String buyerPhone;
    private String country;
    private String state;
    private String city;
    private String address;
    private String postalCode;
    private final String currency;
    private BigDecimal totalAmount;
    private String cleanStatus;               // CLEAN/DIRTY/FIXED
    private String dirtyReason;
    private Instant paidAt;
    private Instant cancelledAt;
    private String remark;
    private final List<OrderLine> lines = new ArrayList<>();

    public Order(String orderId, String scOrderNo, String platformOrderNo,
                 String shopId, String platform, String currency, String remark) {
        if (scOrderNo == null || scOrderNo.isBlank()) throw new IllegalArgumentException("scOrderNo 不能为空");
        if (platformOrderNo == null || platformOrderNo.isBlank()) throw new IllegalArgumentException("平台单号不能为空");
        if (shopId == null || shopId.isBlank()) throw new IllegalArgumentException("店铺不能为空");
        if (platform == null || platform.isBlank()) throw new IllegalArgumentException("平台不能为空");
        this.orderId = orderId;
        this.scOrderNo = scOrderNo;
        this.platformOrderNo = platformOrderNo;
        this.shopId = shopId;
        this.platform = platform;
        this.currency = currency == null || currency.isBlank() ? "USD" : currency;
        this.remark = remark;
        this.status = OrderStatus.CREATED;
        this.totalAmount = BigDecimal.ZERO;
        this.cleanStatus = "CLEAN";
    }

    @Override
    public String id() { return orderId; }

    /** 添加订单行（仅 CREATED 且未支付前）。金额自动汇总。 */
    public void addLine(OrderLine line) {
        if (status != OrderStatus.CREATED) {
            throw new IllegalStateException("状态 " + status + " 不可加行项");
        }
        lines.add(line);
        recalcTotal();
    }

    private void recalcTotal() {
        this.totalAmount = lines.stream()
                .map(OrderLine::lineAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 收货地址（清洗归一后写入）。 */
    public void fillAddress(String buyerName, String buyerPhone, String country,
                            String state, String city, String address, String postalCode) {
        if (status != OrderStatus.CREATED) throw new IllegalStateException("已支付订单不可改地址");
        this.buyerName = buyerName;
        this.buyerPhone = buyerPhone;
        this.country = country;
        this.state = state;
        this.city = city;
        this.address = address;
        this.postalCode = postalCode;
    }

    /** 标记脏单（清洗拒绝：缺地址/缺 SKU/金额异常等）。 */
    public void markDirty(String reason) {
        if (status != OrderStatus.CREATED) throw new IllegalStateException("已支付订单不可标脏");
        this.cleanStatus = "DIRTY";
        this.dirtyReason = reason;
    }

    /** 接入完成（清洗后建单即发创建事件，无论 CLEAN/DIRTY——原始事实先行）。 */
    public void markIngested() {
        if (status != OrderStatus.CREATED) throw notAllowed("接入", OrderStatus.CREATED);
        registerEvent(new OrderCreatedEvent(DomainEvent.meta(), orderId, scOrderNo,
                platform, shopId, currency, snapshotLines(), Instant.now()));
    }

    /** 人工修复脏单（修复后回 CLEAN）。 */
    public void fix() {
        if (!"DIRTY".equals(cleanStatus)) throw new IllegalStateException("非脏单不可修复");
        this.cleanStatus = "FIXED";
        this.dirtyReason = null;
    }

    /** 支付确认：发布 OrderPaidEvent → 履约域占用库存、财务域记账。 */
    public void pay() {
        if (status != OrderStatus.CREATED) throw notAllowed("支付", OrderStatus.CREATED);
        if ("DIRTY".equals(cleanStatus)) throw new IllegalStateException("脏单不可支付，请先修复");
        if (lines.isEmpty()) throw new IllegalStateException("订单无行项，不可支付");
        this.status = OrderStatus.PAID;
        this.paidAt = Instant.now();
        registerEvent(new OrderPaidEvent(DomainEvent.meta(), orderId, scOrderNo,
                platform, shopId, totalAmount, currency, snapshotLines(), paidAt));
    }

    /** 取消：CREATED/PAID 均可（PAID 取消需履约域配合释放占用——通过事件通知）。 */
    public void cancel(String reason) {
        if (status.isTerminal()) throw notAllowed("取消", status);
        this.status = OrderStatus.CANCELLED;
        this.cancelledAt = Instant.now();
        this.remark = (remark == null ? "" : remark) + " [取消：" + reason + "]";
        registerEvent(new OrderCancelledEvent(DomainEvent.meta(), orderId, scOrderNo,
                platform, shopId, reason, snapshotLines(), cancelledAt));
    }

    private List<OrderLine> snapshotLines() { return List.copyOf(lines); }

    private IllegalStateException notAllowed(String action, OrderStatus expected) {
        return new IllegalStateException(
                String.format("当前状态 %s 不允许「%s」（需 %s）", status, action, expected));
    }

    // ===== getters =====
    public String getOrderId() { return orderId; }
    public String getScOrderNo() { return scOrderNo; }
    public String getPlatformOrderNo() { return platformOrderNo; }
    public String getShopId() { return shopId; }
    public String getPlatform() { return platform; }
    public OrderStatus getStatus() { return status; }
    public String getBuyerName() { return buyerName; }
    public String getBuyerPhone() { return buyerPhone; }
    public String getCountry() { return country; }
    public String getState() { return state; }
    public String getCity() { return city; }
    public String getAddress() { return address; }
    public String getPostalCode() { return postalCode; }
    public String getCurrency() { return currency; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getCleanStatus() { return cleanStatus; }
    public String getDirtyReason() { return dirtyReason; }
    public Instant getPaidAt() { return paidAt; }
    public Instant getCancelledAt() { return cancelledAt; }
    public String getRemark() { return remark; }
    public List<OrderLine> getLines() { return List.copyOf(lines); }

    // ===== 仓储重建 =====
    public void loadStatus(OrderStatus s) { this.status = s; }
    public void loadLines(List<OrderLine> loaded) {
        this.lines.clear();
        if (loaded != null) this.lines.addAll(loaded);
        recalcTotal();
    }
    public void loadAddress(String buyerName, String buyerPhone, String country,
                            String state, String city, String address, String postalCode) {
        this.buyerName = buyerName; this.buyerPhone = buyerPhone; this.country = country;
        this.state = state; this.city = city; this.address = address; this.postalCode = postalCode;
    }
    public void loadCleanInfo(String cleanStatus, String dirtyReason) {
        this.cleanStatus = cleanStatus; this.dirtyReason = dirtyReason;
    }
    public void loadPaidAt(Instant t) { this.paidAt = t; }
    public void loadCancelledAt(Instant t) { this.cancelledAt = t; }
    public void loadRemark(String r) { if (r != null) this.remark = r; }
    /** 事件重放（仓储重建时不清事件）。 */
    public OrderCreatedEvent newCreatedEvent() {
        return new OrderCreatedEvent(DomainEvent.meta(), orderId, scOrderNo,
                platform, shopId, currency, snapshotLines(), Instant.now());
    }
}
