package cn.chenxiky.inventory.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.inventory.domain.model.MovementType;
import cn.chenxiky.inventory.domain.model.StockItem;
import cn.chenxiky.inventory.domain.model.StockQuota;
import cn.chenxiky.inventory.domain.repository.StockItemRepository;
import cn.chenxiky.inventory.infrastructure.persistence.StockItemRepositoryImpl;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 库存应用服务：四口径变更唯一入口。
 *
 * <p>写路径三件套（同事务）：
 * ① 幂等检查（idempotency_key = refType:refId:type）② 聚合口径变更（乐观锁）③ 流水 + outbox 落库。
 * 并发冲突自动重试最多 3 次（乐观锁）。
 */
@Service
public class InventoryApplicationService {

    private final StockItemRepository repository;
    private final StockItemRepositoryImpl repoImpl;

    public InventoryApplicationService(StockItemRepository repository, StockItemRepositoryImpl repoImpl) {
        this.repository = repository;
        this.repoImpl = repoImpl;
    }

    // ===== 查询 =====

    public Map<String, Object> list(int pageNum, int pageSize, String skuCode, String warehouseId) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<StockItem> rows = repository.findPage((num - 1) * size, size, skuCode, warehouseId);
        long total = repository.count(skuCode, warehouseId);
        return Map.of("rows", rows.stream().map(this::toView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    public StockItem get(String itemId) {
        return repository.findById(itemId)
                .orElseThrow(() -> new BizException(404, "库存记录不存在：" + itemId));
    }

    public StockItem getBySkuAndWarehouse(String skuCode, String warehouseId) {
        return repository.findBySkuAndWarehouse(skuCode, warehouseId)
                .orElseThrow(() -> new BizException(404,
                        String.format("库存记录不存在：SKU=%s 仓=%s", skuCode, warehouseId)));
    }

    // ===== 建档 =====

    /** 建库存记录（SKU × 仓库）。已存在则 409。 */
    @Transactional
    public StockItem create(String skuCode, String warehouseId, int reorderPoint, String remark) {
        if (repository.findBySkuAndWarehouse(skuCode, warehouseId).isPresent()) {
            throw new BizException(409, String.format("库存记录已存在：SKU=%s 仓=%s", skuCode, warehouseId));
        }
        StockItem item = new StockItem("stk-" + UUID.randomUUID(), skuCode, warehouseId,
                reorderPoint, remark);
        return repository.save(item);
    }

    // ===== 口径变更（写路径唯一入口）=====

    /**
     * 入库（采购到货 / 退货入库）：available += n。
     * 幂等键：{refType}:{refId}:INBOUND
     */
    @Transactional
    public StockItem inbound(String skuCode, String warehouseId, int qty,
                             String refType, String refId, String operator) {
        return applyMovement(skuCode, warehouseId, MovementType.INBOUND, qty,
                refType, refId, operator, false);
    }

    /** 采购下单登记在途：inbound += n（不动 available）。 */
    @Transactional
    public StockItem registerInbound(String skuCode, String warehouseId, int qty,
                                     String poNo, String operator) {
        return applyMovement(skuCode, warehouseId, null, qty, "PO", poNo, operator, true);
    }

    /** 在途到货：inbound -= n, available += n。 */
    @Transactional
    public StockItem inboundArrive(String skuCode, String warehouseId, int qty,
                                   String refType, String refId, String operator) {
        return applyMovement(skuCode, warehouseId, MovementType.INBOUND_ARRIVE, qty,
                refType, refId, operator, false);
    }

    /** 占用（订单分配）：available -= n, occupied += n。 */
    @Transactional
    public StockItem occupy(String skuCode, String warehouseId, int qty,
                            String refType, String refId, String operator) {
        return applyMovement(skuCode, warehouseId, MovementType.OCCUPY, qty,
                refType, refId, operator, false);
    }

    /** 释放（订单取消）：occupied -= n, available += n。 */
    @Transactional
    public StockItem release(String skuCode, String warehouseId, int qty,
                             String refType, String refId, String operator) {
        return applyMovement(skuCode, warehouseId, MovementType.RELEASE, qty,
                refType, refId, operator, false);
    }

    /** 出库（拣货出库）：occupied -= n（先占用后出库）。 */
    @Transactional
    public StockItem outbound(String skuCode, String warehouseId, int qty,
                              String refType, String refId, String operator) {
        return applyMovement(skuCode, warehouseId, MovementType.OUTBOUND, qty,
                refType, refId, operator, false);
    }

    /** 锁定（巡检/冻结）：available -= n, locked += n。 */
    @Transactional
    public StockItem lock(String skuCode, String warehouseId, int qty,
                          String refType, String refId, String operator) {
        return applyMovement(skuCode, warehouseId, MovementType.LOCK, qty,
                refType, refId, operator, false);
    }

    /** 解锁：locked -= n, available += n。 */
    @Transactional
    public StockItem unlock(String skuCode, String warehouseId, int qty,
                            String refType, String refId, String operator) {
        return applyMovement(skuCode, warehouseId, MovementType.UNLOCK, qty,
                refType, refId, operator, false);
    }

    /** 账实调整：直接修正某口径（可正可负，巡检依据入 ref）。 */
    @Transactional
    public StockItem adjust(String skuCode, String warehouseId, StockQuota quota, int delta,
                            String refType, String refId, String operator) {
        String idemKey = idemKey(refType, refId, "ADJUST:" + quota);
        if (repository.existsIdempotencyKey(idemKey)) {
            return getBySkuAndWarehouse(skuCode, warehouseId);  // 幂等返回
        }
        StockItem item = getBySkuAndWarehouse(skuCode, warehouseId);
        item.adjustQuota(quota, delta, refType, refId);
        persist(item, delta, "ADJUST:" + quota, refType, refId, idemKey, operator);
        return item;
    }

    /** 设再订货点。 */
    @Transactional
    public StockItem setReorderPoint(String itemId, int reorderPoint) {
        StockItem item = get(itemId);
        item.setReorderPoint(reorderPoint);
        return repository.save(item);
    }

    /** 冻结/解冻。 */
    @Transactional
    public StockItem freeze(String itemId, boolean freeze) {
        StockItem item = get(itemId);
        if (freeze) item.freeze(); else item.unfreeze();
        return repository.save(item);
    }

    // ===== 内部：口径变更统一执行（幂等 + 乐观锁重试）=====

    private StockItem applyMovement(String skuCode, String warehouseId, MovementType type,
                                    int qty, String refType, String refId, String operator,
                                    boolean inboundOnly) {
        String idemKey = idemKey(refType, refId, type == null ? "INBOUND_ONLY" : type.name());
        // ① 幂等：已执行过直接返回当前状态
        if (repository.existsIdempotencyKey(idemKey)) {
            return getBySkuAndWarehouse(skuCode, warehouseId);
        }
        // ② 乐观锁重试最多 3 次
        BizException lastBiz = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                StockItem item = getBySkuAndWarehouse(skuCode, warehouseId);
                if (inboundOnly) {
                    item.addInbound(qty, refId);
                } else {
                    item.apply(type, qty, refType, refId);
                }
                int delta = switch (type == null ? MovementType.INBOUND : type) {
                    case INBOUND -> qty;
                    case INBOUND_ARRIVE -> qty;
                    case OCCUPY, LOCK -> qty;
                    case RELEASE, UNLOCK -> -qty;
                    case OUTBOUND -> -qty;
                    case ADJUST -> qty;
                };
                persist(item, delta,
                        type == null ? "INBOUND_ONLY" : type.name(),
                        refType, refId, idemKey, operator);
                return item;
            } catch (OptimisticLockingFailureException e) {
                // 并发冲突，重试
            } catch (IllegalStateException e) {
                throw new BizException(409, e.getMessage());
            } catch (IllegalArgumentException e) {
                throw new BizException(400, e.getMessage());
            }
        }
        throw new BizException(409, "库存并发冲突，重试后仍失败，请稍后重试");
    }

    private void persist(StockItem item, int qtyDelta, String movementType,
                         String refType, String refId, String idemKey, String operator) {
        // ③ 流水 + outbox + 聚合落库（调用方事务内）
        repository.save(item);
        repoImpl.insertMovement(item.getItemId(), item.getSkuCode(), item.getWarehouseId(),
                movementType, qtyDelta, refType, refId, idemKey, operator);
        for (cn.chenxiky.common.ddd.DomainEvent event : item.pullEvents()) {
            repoImpl.insertOutbox(event, item.getItemId());
        }
    }

    private String idemKey(String refType, String refId, String action) {
        return refType + ":" + refId + ":" + action;
    }

    public Map<String, Object> toView(StockItem i) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("itemId", i.getItemId());
        v.put("skuCode", i.getSkuCode());
        v.put("warehouseId", i.getWarehouseId());
        v.put("qtyAvailable", i.getQtyAvailable());
        v.put("qtyInbound", i.getQtyInbound());
        v.put("qtyOccupied", i.getQtyOccupied());
        v.put("qtyLocked", i.getQtyLocked());
        v.put("reorderPoint", i.getReorderPoint());
        v.put("status", i.getStatus().name());
        v.put("remark", i.getRemark());
        return v;
    }
}
