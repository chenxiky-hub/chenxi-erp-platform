package cn.chenxiky.procurement.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.procurement.domain.event.PrConvertedEvent;
import cn.chenxiky.procurement.domain.model.PrLine;
import cn.chenxiky.procurement.domain.model.PrStatus;
import cn.chenxiky.procurement.domain.model.PurchaseRequest;
import cn.chenxiky.procurement.domain.repository.PurchaseRequestRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 请购单仓储实现。 */
@Repository
public class PurchaseRequestRepositoryImpl implements PurchaseRequestRepository {

    private final PurchaseRequestMapper prMapper;
    private final PrLineMapper lineMapper;
    private final PoOutboxMapper outboxMapper;

    public PurchaseRequestRepositoryImpl(PurchaseRequestMapper prMapper, PrLineMapper lineMapper,
                                         PoOutboxMapper outboxMapper) {
        this.prMapper = prMapper;
        this.lineMapper = lineMapper;
        this.outboxMapper = outboxMapper;
    }

    @Override
    @Transactional
    public PurchaseRequest save(PurchaseRequest pr) {
        PurchaseRequestEntity row = toEntity(pr);
        if (prMapper.selectById(pr.id()) == null) {
            row.setCreatedAt(now());
            prMapper.insert(row);
        } else {
            row.setUpdatedAt(now());
            prMapper.updateById(row);
        }
        lineMapper.delete(Wrappers.<PrLineEntity>lambdaQuery()
                .eq(PrLineEntity::getPrId, pr.id()));
        for (PrLine line : pr.getLines()) {
            lineMapper.insert(toEntity(line));
        }
        for (DomainEvent event : pr.pullEvents()) {
            String topic = event instanceof PrConvertedEvent ? "procurement.pr.converted"
                    : "procurement.pr.unknown";
            PoOutboxEntity e = new PoOutboxEntity();
            e.setEventId(UUID.randomUUID().toString());
            e.setAggregateId(pr.id());
            e.setPayload(String.format("{\"topic\":\"%s\",\"prNo\":\"%s\",\"requisitionId\":\"%s\"}",
                    topic, pr.getPrNo(), pr.getRequisitionId() == null ? "" : pr.getRequisitionId()));
            e.setOccurredAt(now());
            outboxMapper.insert(e);
        }
        return pr;
    }

    @Override
    public Optional<PurchaseRequest> findById(String prId) {
        return Optional.ofNullable(prMapper.selectById(prId)).map(this::toAggregate);
    }

    @Override
    public List<PurchaseRequest> findPage(int offset, int limit, String status, String keyword) {
        return prMapper.selectList(Wrappers.<PurchaseRequestEntity>lambdaQuery()
                        .eq(status != null && !status.isBlank(), PurchaseRequestEntity::getStatus, status)
                        .and(keyword != null && !keyword.isBlank(), w -> w
                                .like(PurchaseRequestEntity::getPrNo, keyword)
                                .or().like(PurchaseRequestEntity::getRemark, keyword))
                        .orderByDesc(PurchaseRequestEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toAggregate).toList();
    }

    @Override
    public long count(String status, String keyword) {
        return prMapper.selectCount(Wrappers.<PurchaseRequestEntity>lambdaQuery()
                .eq(status != null && !status.isBlank(), PurchaseRequestEntity::getStatus, status)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(PurchaseRequestEntity::getPrNo, keyword)
                        .or().like(PurchaseRequestEntity::getRemark, keyword)));
    }

    private PurchaseRequestEntity toEntity(PurchaseRequest pr) {
        PurchaseRequestEntity e = new PurchaseRequestEntity();
        e.setPrId(pr.getPrId());
        e.setPrNo(pr.getPrNo());
        e.setRequisitionId(pr.getRequisitionId());
        e.setStatus(pr.getStatus().name());
        e.setCreatedBy(pr.getCreatedBy());
        e.setRemark(pr.getRemark());
        return e;
    }

    private PrLineEntity toEntity(PrLine line) {
        PrLineEntity e = new PrLineEntity();
        e.setLineId(line.getLineId());
        e.setPrId(line.getPrId());
        e.setSku(line.getSku());
        e.setQty(line.getQty());
        e.setSupplierId(line.getSupplierId());
        e.setUnitPrice(line.getUnitPrice());
        e.setConvertedQty(line.getConvertedQty());
        e.setRemark(line.getRemark());
        return e;
    }

    private PurchaseRequest toAggregate(PurchaseRequestEntity e) {
        PurchaseRequest pr = new PurchaseRequest(e.getPrId(), e.getPrNo(), e.getRequisitionId(),
                e.getCreatedBy(), e.getRemark());
        pr.loadStatus(PrStatus.of(e.getStatus()));
        List<PrLine> lines = lineMapper.selectList(Wrappers.<PrLineEntity>lambdaQuery()
                        .eq(PrLineEntity::getPrId, e.getPrId())
                        .orderByAsc(PrLineEntity::getLineId))
                .stream().map(l -> {
                    PrLine line = new PrLine(l.getLineId(), l.getPrId(), l.getSku(),
                            l.getQty(), l.getSupplierId(), l.getRemark());
                    line.loadUnitPrice(l.getUnitPrice());
                    line.loadConvertedQty(l.getConvertedQty());
                    return line;
                }).toList();
        pr.loadLines(lines);
        return pr;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
