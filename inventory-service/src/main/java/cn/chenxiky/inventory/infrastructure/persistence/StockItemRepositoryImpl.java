package cn.chenxiky.inventory.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.inventory.domain.event.StockChangedEvent;
import cn.chenxiky.inventory.domain.event.StockLowEvent;
import cn.chenxiky.inventory.domain.model.StockItem;
import cn.chenxiky.inventory.domain.model.StockItemStatus;
import cn.chenxiky.inventory.domain.repository.StockItemRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 库存仓储实现：乐观锁（version）+ 流水 append-only + outbox 同事务。
 * 并发扣减冲突时抛 OptimisticLockingFailureException，application 层重试。
 */
@Repository
public class StockItemRepositoryImpl implements StockItemRepository {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final StockItemMapper itemMapper;
    private final StockMovementMapper movementMapper;
    private final InventoryOutboxMapper outboxMapper;

    public StockItemRepositoryImpl(StockItemMapper itemMapper,
                                   StockMovementMapper movementMapper,
                                   InventoryOutboxMapper outboxMapper) {
        this.itemMapper = itemMapper;
        this.movementMapper = movementMapper;
        this.outboxMapper = outboxMapper;
    }

    @Override
    @Transactional
    public StockItem save(StockItem item) {
        StockItemEntity row = toEntity(item);
        if (itemMapper.selectById(item.id()) == null) {
            row.setCreatedAt(now());
            itemMapper.insert(row);
        } else {
            row.setUpdatedAt(now());
            int updated = itemMapper.updateById(row);
            if (updated == 0) {
                throw new OptimisticLockingFailureException(
                        "库存并发冲突：" + item.getSkuCode() + "@" + item.getWarehouseId());
            }
        }
        // 流水 + outbox 由 application 层在同一事务写（这里只写聚合）
        return item;
    }

    @Override
    public Optional<StockItem> findById(String itemId) {
        return Optional.ofNullable(itemMapper.selectById(itemId)).map(this::toAggregate);
    }

    @Override
    public Optional<StockItem> findBySkuAndWarehouse(String skuCode, String warehouseId) {
        return Optional.ofNullable(itemMapper.selectOne(Wrappers.<StockItemEntity>lambdaQuery()
                        .eq(StockItemEntity::getSkuCode, skuCode)
                        .eq(StockItemEntity::getWarehouseId, warehouseId)))
                .map(this::toAggregate);
    }

    @Override
    public List<StockItem> findPage(int offset, int limit, String skuCode, String warehouseId) {
        return itemMapper.selectList(Wrappers.<StockItemEntity>lambdaQuery()
                        .eq(skuCode != null && !skuCode.isBlank(), StockItemEntity::getSkuCode, skuCode)
                        .eq(warehouseId != null && !warehouseId.isBlank(), StockItemEntity::getWarehouseId, warehouseId)
                        .orderByDesc(StockItemEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toAggregate).toList();
    }

    @Override
    public long count(String skuCode, String warehouseId) {
        return itemMapper.selectCount(Wrappers.<StockItemEntity>lambdaQuery()
                .eq(skuCode != null && !skuCode.isBlank(), StockItemEntity::getSkuCode, skuCode)
                .eq(warehouseId != null && !warehouseId.isBlank(), StockItemEntity::getWarehouseId, warehouseId));
    }

    @Override
    public boolean existsIdempotencyKey(String idempotencyKey) {
        return movementMapper.selectCount(Wrappers.<StockMovementEntity>lambdaQuery()
                .eq(StockMovementEntity::getIdempotencyKey, idempotencyKey)) > 0;
    }

    /** 流水落库（application 层同事务调用）。 */
    @Transactional
    public void insertMovement(String itemId, String skuCode, String warehouseId,
                               String movementType, int qtyDelta, String refType, String refId,
                               String idempotencyKey, String operator) {
        StockMovementEntity m = new StockMovementEntity();
        m.setMovementId("mv-" + UUID.randomUUID());
        m.setItemId(itemId);
        m.setSkuCode(skuCode);
        m.setWarehouseId(warehouseId);
        m.setMovementType(movementType);
        m.setQtyDelta(qtyDelta);
        m.setRefType(refType);
        m.setRefId(refId);
        m.setIdempotencyKey(idempotencyKey);
        m.setOperator(operator);
        m.setCreatedAt(now());
        movementMapper.insert(m);
    }

    /** 事件 outbox 落库（application 层同事务调用）。 */
    @Transactional
    public void insertOutbox(DomainEvent event, String aggregateId) {
        InventoryOutboxEntity e = new InventoryOutboxEntity();
        e.setEventId(event.eventId());
        e.setAggregateId(aggregateId);
        e.setPayload(toPayload(event));
        e.setOccurredAt(now());
        outboxMapper.insert(e);
    }

    private String toPayload(DomainEvent event) {
        try {
            if (event instanceof StockChangedEvent ev) {
                return String.format(
                        "{\"topic\":\"inventory.changed\",\"itemId\":\"%s\",\"skuCode\":\"%s\",\"warehouseId\":\"%s\"," +
                                "\"movementType\":\"%s\",\"qtyDelta\":%d,\"refType\":\"%s\",\"refId\":\"%s\"," +
                                "\"availableAfter\":%d,\"occupiedAfter\":%d}",
                        ev.itemId(), ev.skuCode(), ev.warehouseId(), ev.movementType(),
                        ev.qtyDelta(), ev.refType(), ev.refId(),
                        ev.availableAfter(), ev.occupiedAfter());
            }
            if (event instanceof StockLowEvent ev) {
                return String.format(
                        "{\"topic\":\"inventory.low\",\"skuCode\":\"%s\",\"warehouseId\":\"%s\"," +
                                "\"available\":%d,\"reorderPoint\":%d}",
                        ev.skuCode(), ev.warehouseId(), ev.available(), ev.reorderPoint());
            }
        } catch (Exception ignored) { }
        return "{}";
    }

    private StockItemEntity toEntity(StockItem i) {
        StockItemEntity e = new StockItemEntity();
        e.setItemId(i.getItemId());
        e.setSkuCode(i.getSkuCode());
        e.setWarehouseId(i.getWarehouseId());
        e.setQtyAvailable(i.getQtyAvailable());
        e.setQtyInbound(i.getQtyInbound());
        e.setQtyOccupied(i.getQtyOccupied());
        e.setQtyLocked(i.getQtyLocked());
        e.setReorderPoint(i.getReorderPoint());
        e.setBatchNo(i.getBatchNo());
        e.setStatus(i.getStatus().name());
        e.setRemark(i.getRemark());
        return e;
    }

    private StockItem toAggregate(StockItemEntity e) {
        StockItem i = new StockItem(e.getItemId(), e.getSkuCode(), e.getWarehouseId(),
                e.getReorderPoint(), e.getRemark());
        i.loadQuotas(e.getQtyAvailable(), e.getQtyInbound(), e.getQtyOccupied(), e.getQtyLocked());
        i.loadStatus(StockItemStatus.of(e.getStatus()));
        i.loadBatchNo(e.getBatchNo());
        return i;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
