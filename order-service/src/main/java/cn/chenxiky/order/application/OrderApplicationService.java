package cn.chenxiky.order.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.order.domain.model.Order;
import cn.chenxiky.order.domain.model.OrderLine;
import cn.chenxiky.order.domain.model.OrderStatus;
import cn.chenxiky.order.domain.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 订单应用服务：平台接入 → 清洗 → 主表 → 状态机 → 事件。
 * 清洗规则（脏单判定）：缺 SKU / 数量非法 / 金额异常（行合计≠总额超容差）/ 缺地址。
 */
@Service
public class OrderApplicationService {

    private final OrderRepository repository;

    public OrderApplicationService(OrderRepository repository) {
        this.repository = repository;
    }

    // ===== 查询 =====

    public Map<String, Object> list(int pageNum, int pageSize, String status,
                                    String platform, String cleanStatus, String keyword) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        OrderStatus st = status == null || status.isBlank() ? null : OrderStatus.of(status);
        List<Order> rows = repository.findPage((num - 1) * size, size, st, platform, cleanStatus, keyword);
        long total = repository.count(st, platform, cleanStatus, keyword);
        return Map.of("rows", rows.stream().map(this::toView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    public Order get(String orderId) {
        return repository.findById(orderId)
                .orElseThrow(() -> new BizException(404, "订单不存在：" + orderId));
    }

    // ===== 平台接入（原始报文 → 清洗 → 主表）=====

    /**
     * 平台订单接入：接收平台原始单，清洗归一后建统一主表。
     * 脏单不进主流程（标 DIRTY 等人工修复）；同平台单号幂等（已存在直接返回）。
     *
     * @param body 平台报文字段：platformOrderNo/shopId/platform/currency/lines[]/address{...}
     */
    @Transactional
    public Order ingest(Map<String, Object> body) {
        String platform = str(body, "platform");
        String platformOrderNo = str(body, "platformOrderNo");
        if (platform == null || platformOrderNo == null) {
            throw new BizException(400, "platform 与 platformOrderNo 必填");
        }
        // 幂等：同平台同单号已接入过，直接返回已有单
        Order existing = repository.findByPlatformOrderNo(platform, platformOrderNo).orElse(null);
        if (existing != null) return existing;

        String shopId = str(body, "shopId");
        if (shopId == null) throw new BizException(400, "shopId 必填");
        List<Map<String, Object>> lineBodies = castLines(body.get("lines"));
        if (lineBodies == null || lineBodies.isEmpty()) {
            throw new BizException(400, "订单至少一行行项");
        }

        String orderId = "ord-" + UUID.randomUUID();
        String scOrderNo = nextScOrderNo();
        Order order = new Order(orderId, scOrderNo, platformOrderNo, shopId,
                platform, str(body, "currency"), null);

        // 行项清洗：SKU 必须有内部映射（此处简化：直接用传入 skuCode）
        List<String> dirtyReasons = new ArrayList<>();
        for (Map<String, Object> lb : lineBodies) {
            String sku = str(lb, "skuCode");
            Integer qty = intOrNull(lb, "qty");
            BigDecimal price = decOrNull(lb, "unitPrice");
            if (sku == null || sku.isBlank()) {
                dirtyReasons.add("行项缺 SKU");
                continue;
            }
            if (qty == null || qty <= 0) {
                dirtyReasons.add("行项数量非法");
                continue;
            }
            order.addLine(new OrderLine("ol-" + UUID.randomUUID(), orderId,
                    sku, str(lb, "platformSku"), qty, price == null ? BigDecimal.ZERO : price));
        }
        // 地址清洗
        @SuppressWarnings("unchecked")
        Map<String, Object> addr = (Map<String, Object>) body.getOrDefault("address", Map.of());
        order.fillAddress(str(addr, "buyerName"), str(addr, "buyerPhone"), str(addr, "country"),
                str(addr, "state"), str(addr, "city"), str(addr, "address"), str(addr, "postalCode"));
        if (order.getAddress() == null || order.getAddress().isBlank()) {
            dirtyReasons.add("缺收货地址");
        }
        // 脏单判定
        if (!dirtyReasons.isEmpty()) {
            order.markDirty(String.join("; ", dirtyReasons));
        }
        order.markIngested();
        return repository.save(order);
    }

    /** 人工修复脏单。 */
    @Transactional
    public Order fix(String orderId) {
        Order order = get(orderId);
        try {
            order.fix();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(order);
    }

    /** 支付确认（发布 OrderPaidEvent）。 */
    @Transactional
    public Order pay(String orderId) {
        Order order = get(orderId);
        try {
            order.pay();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(order);
    }

    /** 取消。 */
    @Transactional
    public Order cancel(String orderId, String reason) {
        Order order = get(orderId);
        try {
            order.cancel(reason);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(order);
    }

    // ===== helpers =====

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> castLines(Object raw) {
        return (List<Map<String, Object>>) raw;
    }

    private String str(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? null : String.valueOf(v);
    }

    private Integer intOrNull(Map<String, Object> m, String k) {
        Object v = m.get(k);
        try {
            return v == null ? null : Integer.parseInt(String.valueOf(v));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private BigDecimal decOrNull(Map<String, Object> m, String k) {
        Object v = m.get(k);
        try {
            return v == null ? null : new BigDecimal(String.valueOf(v));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String nextScOrderNo() {
        return "SC" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + String.format("%06d", Math.abs(System.nanoTime() % 1_000_000));
    }

    public Map<String, Object> toView(Order o) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("orderId", o.getOrderId());
        v.put("scOrderNo", o.getScOrderNo());
        v.put("platformOrderNo", o.getPlatformOrderNo());
        v.put("shopId", o.getShopId());
        v.put("platform", o.getPlatform());
        v.put("status", o.getStatus().name());
        v.put("buyerName", o.getBuyerName());
        v.put("country", o.getCountry());
        v.put("state", o.getState());
        v.put("city", o.getCity());
        v.put("address", o.getAddress());
        v.put("currency", o.getCurrency());
        v.put("totalAmount", o.getTotalAmount());
        v.put("cleanStatus", o.getCleanStatus());
        v.put("dirtyReason", o.getDirtyReason());
        v.put("remark", o.getRemark());
        v.put("lines", o.getLines().stream().map(l -> Map.of(
                "skuCode", l.getSkuCode(), "qty", l.getQty(),
                "unitPrice", l.getUnitPrice(), "lineAmount", l.lineAmount())).toList());
        return v;
    }
}
