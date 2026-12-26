package cn.chenxiky.fulfillment.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.fulfillment.domain.model.OutboundLine;
import cn.chenxiky.fulfillment.domain.model.OutboundOrder;
import cn.chenxiky.fulfillment.domain.model.OutboundStatus;
import cn.chenxiky.fulfillment.domain.repository.OutboundRepository;
import cn.chenxiky.fulfillment.infrastructure.client.InventoryClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 履约应用服务：订单已支付 → 建出库单 + 占用库存 → 拣货 → 标发（trackingNo）→ 已出库事件。
 * 取消编排：释放已占用库存（逐行 release）再落状态。
 */
@Service
public class FulfillmentApplicationService {

    private final OutboundRepository repository;
    private final InventoryClient inventoryClient;

    public FulfillmentApplicationService(OutboundRepository repository, InventoryClient inventoryClient) {
        this.repository = repository;
        this.inventoryClient = inventoryClient;
    }

    // ===== 查询 =====

    public Map<String, Object> list(int pageNum, int pageSize, String status,
                                    String warehouseId, String keyword) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        OutboundStatus st = status == null || status.isBlank() ? null : OutboundStatus.of(status);
        List<OutboundOrder> rows = repository.findPage((num - 1) * size, size, st, warehouseId, keyword);
        long total = repository.count(st, warehouseId, keyword);
        return Map.of("rows", rows.stream().map(this::toView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    public OutboundOrder get(String outboundId) {
        return repository.findById(outboundId)
                .orElseThrow(() -> new BizException(404, "出库单不存在：" + outboundId));
    }

    // ===== 建单 + 占用（核心用例：订单已支付入口）=====

    /**
     * 从已支付订单建出库单并逐行占用库存。
     * 任一行占用失败：整单留在 CREATED（已占用行立即释放），发 AllocationFailedEvent。
     */
    @Transactional
    public OutboundOrder createFromOrder(String orderId, String scOrderNo, String shopId,
                                         String platform, String warehouseId,
                                         List<Map<String, Object>> lines) {
        if (repository.findByOrderId(orderId).isPresent()) {
            throw new BizException(409, "该订单已生成出库单（幂等）：orderId=" + orderId);
        }
        if (lines == null || lines.isEmpty()) throw new BizException(400, "行项不能为空");

        String outboundId = "ob-" + UUID.randomUUID();
        OutboundOrder order = new OutboundOrder(outboundId, nextOutboundNo(), orderId, scOrderNo,
                shopId, platform, warehouseId, null);
        for (Map<String, Object> lb : lines) {
            String sku = String.valueOf(lb.get("skuCode"));
            int qty = Integer.parseInt(String.valueOf(lb.get("qty")));
            order.addLine(new OutboundLine("obl-" + UUID.randomUUID(), outboundId, sku, qty));
        }
        repository.save(order);

        // 逐行占用（跨域调用，逐行可追溯）；失败则回滚已占用行
        StringBuilder failed = new StringBuilder();
        for (OutboundLine line : order.getLines()) {
            String err = inventoryClient.changeQuota("occupy", line.getSkuCode(),
                    warehouseId, line.getQty(), "OUTBOUND", order.getOutboundNo());
            if (err != null) {
                failed.append(line.getSkuCode()).append(":").append(err).append("; ");
                // 回滚本行之前已成功的占用
                for (OutboundLine done : order.getLines()) {
                    if (done == line) break;
                    inventoryClient.changeQuota("release", done.getSkuCode(),
                            warehouseId, done.getQty(), "OUTBOUND", order.getOutboundNo());
                }
                order.markAllocationFailed(failed.toString());
                return repository.save(order);
            }
        }
        order.markAllocated();
        return repository.save(order);
    }

    // ===== 拣货 =====

    @Transactional
    public OutboundOrder startPicking(String outboundId) {
        OutboundOrder order = get(outboundId);
        try {
            order.startPicking();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(order);
    }

    /** 拣货回填：实拣数量回写库存域出库（占用转出）。 */
    @Transactional
    public OutboundOrder pick(String outboundId, String lineId, int pickedQty) {
        OutboundOrder order = get(outboundId);
        try {
            order.pick(lineId, pickedQty);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        // 实拣即出库（占用转出——库存域红线：出库只能扣占用）
        OutboundLine line = order.getLines().stream()
                .filter(l -> l.getLineId().equals(lineId)).findFirst()
                .orElseThrow(() -> new BizException(404, "行项不存在"));
        String err = inventoryClient.changeQuota("outbound", line.getSkuCode(),
                order.getWarehouseId(), pickedQty, "OUTBOUND", order.getOutboundNo());
        if (err != null) {
            throw new BizException(503, "库存出库失败：" + err);
        }
        return repository.save(order);
    }

    @Transactional
    public OutboundOrder completePicking(String outboundId) {
        OutboundOrder order = get(outboundId);
        try {
            order.completePicking();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(order);
    }

    // ===== 标发（trackingNo 衔接物流域）=====

    @Transactional
    public OutboundOrder ship(String outboundId, String trackingNo) {
        OutboundOrder order = get(outboundId);
        try {
            order.ship(trackingNo);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(order);
    }

    // ===== 取消（释放占用）=====

    @Transactional
    public OutboundOrder cancel(String outboundId, String reason) {
        OutboundOrder order = get(outboundId);
        boolean hadAllocation = order.hasAllocation();
        try {
            order.cancel(reason);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        // 释放占用（只释放未出库部分：qty - pickedQty）
        if (hadAllocation) {
            for (OutboundLine line : order.getLines()) {
                int remain = line.getQty() - line.getPickedQty();
                if (remain > 0) {
                    // 失败不阻断取消（占用释放失败留人工，状态已落）
                    inventoryClient.changeQuota("release", line.getSkuCode(),
                            order.getWarehouseId(), remain, "OUTBOUND", order.getOutboundNo());
                }
            }
        }
        return repository.save(order);
    }

    private String nextOutboundNo() {
        return "OB" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + String.format("%06d", Math.abs(System.nanoTime() % 1_000_000));
    }

    public Map<String, Object> toView(OutboundOrder o) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("outboundId", o.getOutboundId());
        v.put("outboundNo", o.getOutboundNo());
        v.put("orderId", o.getOrderId());
        v.put("scOrderNo", o.getScOrderNo());
        v.put("platform", o.getPlatform());
        v.put("warehouseId", o.getWarehouseId());
        v.put("status", o.getStatus().name());
        v.put("trackingNo", o.getTrackingNo());
        v.put("remark", o.getRemark());
        v.put("lines", o.getLines().stream().map(l -> Map.of(
                "lineId", l.getLineId(), "skuCode", l.getSkuCode(),
                "qty", l.getQty(), "pickedQty", l.getPickedQty())).toList());
        return v;
    }
}
