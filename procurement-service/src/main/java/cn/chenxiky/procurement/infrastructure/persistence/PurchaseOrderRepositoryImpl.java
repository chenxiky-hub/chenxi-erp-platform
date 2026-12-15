package cn.chenxiky.procurement.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.procurement.domain.event.PoIssuedEvent;
import cn.chenxiky.procurement.domain.event.PoReceivedEvent;
import cn.chenxiky.procurement.domain.event.PoSealedEvent;
import cn.chenxiky.procurement.domain.model.PoLine;
import cn.chenxiky.procurement.domain.model.PoStatus;
import cn.chenxiky.procurement.domain.model.PurchaseOrder;
import cn.chenxiky.procurement.domain.repository.PurchaseOrderRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * PO 仓储实现：头表 + 行表 + outbox 同事务维护。
 * 行项整体替换（PO 行项只在 DRAFT 可改，全量重写安全）。
 */
@Repository
public class PurchaseOrderRepositoryImpl implements PurchaseOrderRepository {

    private final PoMapper poMapper;
    private final PoLineMapper lineMapper;
    private final PoOutboxMapper outboxMapper;

    public PurchaseOrderRepositoryImpl(PoMapper poMapper, PoLineMapper lineMapper,
                                       PoOutboxMapper outboxMapper) {
        this.poMapper = poMapper;
        this.lineMapper = lineMapper;
        this.outboxMapper = outboxMapper;
    }

    @Override
    @Transactional
    public PurchaseOrder save(PurchaseOrder po) {
        PoEntity row = toEntity(po);
        if (poMapper.selectById(po.id()) == null) {
            row.setCreatedAt(now());
            poMapper.insert(row);
        } else {
            row.setUpdatedAt(now());
            poMapper.updateById(row);
        }
        // 行项整体替换
        lineMapper.delete(Wrappers.<PoLineEntity>lambdaQuery()
                .eq(PoLineEntity::getPoId, po.id()));
        for (PoLine line : po.getLines()) {
            lineMapper.insert(toEntity(line));
        }
        // 领域事件 → outbox（事务内）
        flushEvents(po);
        return po;
    }

    private void flushEvents(PurchaseOrder po) {
        for (DomainEvent event : po.pullEvents()) {
            String topic = topicOf(event);
            String payload = payloadOf(event);
            PoOutboxEntity e = new PoOutboxEntity();
            e.setEventId(UUID.randomUUID().toString());
            e.setAggregateId(po.id());
            e.setPayload(String.format("{\"topic\":\"%s\",\"poNo\":\"%s\",\"payload\":%s}",
                    topic, po.getPoNo(), payload));
            e.setOccurredAt(now());
            outboxMapper.insert(e);
        }
    }

    private static String topicOf(DomainEvent event) {
        if (event instanceof PoIssuedEvent) return "procurement.po.issued";
        if (event instanceof PoSealedEvent) return "procurement.po.sealed";
        if (event instanceof PoReceivedEvent) return "procurement.po.received";
        return "procurement.po.unknown";
    }

    private String payloadOf(DomainEvent event) {
        if (event instanceof PoIssuedEvent e) {
            return String.format("{\"poId\":\"%s\",\"poNo\":\"%s\",\"supplierId\":\"%s\",\"totalAmount\":\"%s\",\"currency\":\"%s\"}",
                    e.poId(), e.poNo(), e.supplierId(), e.totalAmount(), e.currency());
        }
        if (event instanceof PoSealedEvent e) {
            return String.format("{\"poId\":\"%s\",\"poNo\":\"%s\",\"supplierId\":\"%s\"}",
                    e.poId(), e.poNo(), e.supplierId());
        }
        if (event instanceof PoReceivedEvent e) {
            return String.format("{\"poId\":\"%s\",\"poNo\":\"%s\",\"supplierId\":\"%s\",\"receivedAmount\":\"%s\",\"currency\":\"%s\"}",
                    e.poId(), e.poNo(), e.supplierId(), e.receivedAmount(), e.currency());
        }
        return "{}";
    }

    @Override
    public Optional<PurchaseOrder> findById(String poId) {
        return Optional.ofNullable(poMapper.selectById(poId)).map(this::toAggregate);
    }

    @Override
    public Optional<PurchaseOrder> findByPoNo(String poNo) {
        return Optional.ofNullable(poMapper.selectOne(Wrappers.<PoEntity>lambdaQuery()
                        .eq(PoEntity::getPoNo, poNo)))
                .map(this::toAggregate);
    }

    @Override
    public List<PurchaseOrder> findPage(int offset, int limit, String supplierId, String status, String keyword) {
        return poMapper.selectList(Wrappers.<PoEntity>lambdaQuery()
                        .eq(supplierId != null && !supplierId.isBlank(), PoEntity::getSupplierId, supplierId)
                        .eq(status != null && !status.isBlank(), PoEntity::getStatus, status)
                        .and(keyword != null && !keyword.isBlank(), w -> w
                                .like(PoEntity::getPoNo, keyword)
                                .or().like(PoEntity::getRemark, keyword))
                        .orderByDesc(PoEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toAggregate).toList();
    }

    @Override
    public long count(String supplierId, String status, String keyword) {
        return poMapper.selectCount(Wrappers.<PoEntity>lambdaQuery()
                .eq(supplierId != null && !supplierId.isBlank(), PoEntity::getSupplierId, supplierId)
                .eq(status != null && !status.isBlank(), PoEntity::getStatus, status)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(PoEntity::getPoNo, keyword)
                        .or().like(PoEntity::getRemark, keyword)));
    }

    // ===== PO ↔ Entity =====

    private PoEntity toEntity(PurchaseOrder po) {
        PoEntity e = new PoEntity();
        e.setPoId(po.getPoId());
        e.setPoNo(po.getPoNo());
        e.setSupplierId(po.getSupplierId());
        e.setCurrency(po.getCurrency());
        e.setStatus(po.getStatus().name());
        e.setCreatedBy(po.getCreatedBy());
        e.setApprovalId(po.getApprovalId());
        e.setSealFileUrl(po.getSealFileUrl());
        e.setPromisedDate(po.getPromisedDate());
        e.setRemark(po.getRemark());
        e.setTotalAmount(po.totalAmount());
        return e;
    }

    private PoLineEntity toEntity(PoLine line) {
        PoLineEntity e = new PoLineEntity();
        e.setLineId(line.getLineId());
        e.setPoId(line.getPoId());
        e.setSku(line.getSku());
        e.setQty(line.getQty());
        e.setUnitPrice(line.getUnitPrice());
        e.setReceivedQty(line.getReceivedQty());
        e.setRejectedQty(line.getRejectedQty());
        e.setRemark(line.getRemark());
        return e;
    }

    private PurchaseOrder toAggregate(PoEntity e) {
        PurchaseOrder po = new PurchaseOrder(e.getPoId(), e.getPoNo(), e.getSupplierId(),
                e.getCurrency(), e.getCreatedBy(), e.getRemark(), null);
        po.loadStatus(PoStatus.of(e.getStatus()));
        po.loadApproval(e.getApprovalId());
        po.loadSealFile(e.getSealFileUrl());
        po.loadPromisedDate(e.getPromisedDate());
        List<PoLine> lines = lineMapper.selectList(Wrappers.<PoLineEntity>lambdaQuery()
                        .eq(PoLineEntity::getPoId, e.getPoId())
                        .orderByAsc(PoLineEntity::getLineId))
                .stream().map(this::toLine).toList();
        po.loadLines(lines);
        return po;
    }

    private PoLine toLine(PoLineEntity e) {
        PoLine line = new PoLine(e.getLineId(), e.getPoId(), e.getSku(),
                e.getQty(), e.getUnitPrice(), e.getRemark());
        line.loadReceivedQty(e.getReceivedQty());
        line.loadRejectedQty(e.getRejectedQty());
        return line;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
