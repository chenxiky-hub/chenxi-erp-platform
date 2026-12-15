package cn.chenxiky.procurement.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.procurement.domain.event.RequisitionConfirmedEvent;
import cn.chenxiky.procurement.domain.event.RequisitionConvertedEvent;
import cn.chenxiky.procurement.domain.model.ReqLine;
import cn.chenxiky.procurement.domain.model.Requisition;
import cn.chenxiky.procurement.domain.model.RequisitionStatus;
import cn.chenxiky.procurement.domain.repository.RequisitionRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 备货需求仓储实现：头表 + 行表 + outbox 同事务。 */
@Repository
public class RequisitionRepositoryImpl implements RequisitionRepository {

    private final RequisitionMapper reqMapper;
    private final ReqLineMapper lineMapper;
    private final PoOutboxMapper outboxMapper;

    public RequisitionRepositoryImpl(RequisitionMapper reqMapper, ReqLineMapper lineMapper,
                                     PoOutboxMapper outboxMapper) {
        this.reqMapper = reqMapper;
        this.lineMapper = lineMapper;
        this.outboxMapper = outboxMapper;
    }

    @Override
    @Transactional
    public Requisition save(Requisition req) {
        RequisitionEntity row = toEntity(req);
        if (reqMapper.selectById(req.id()) == null) {
            row.setCreatedAt(now());
            reqMapper.insert(row);
        } else {
            row.setUpdatedAt(now());
            reqMapper.updateById(row);
        }
        lineMapper.delete(Wrappers.<ReqLineEntity>lambdaQuery()
                .eq(ReqLineEntity::getRequisitionId, req.id()));
        for (ReqLine line : req.getLines()) {
            lineMapper.insert(toEntity(line));
        }
        flushEvents(req);
        return req;
    }

    private void flushEvents(Requisition req) {
        for (DomainEvent event : req.pullEvents()) {
            String topic = event instanceof RequisitionConfirmedEvent ? "procurement.requisition.confirmed"
                    : event instanceof RequisitionConvertedEvent ? "procurement.requisition.converted"
                    : "procurement.requisition.unknown";
            PoOutboxEntity e = new PoOutboxEntity();
            e.setEventId(UUID.randomUUID().toString());
            e.setAggregateId(req.id());
            e.setPayload(String.format("{\"topic\":\"%s\",\"reqNo\":\"%s\"}", topic, req.getReqNo()));
            e.setOccurredAt(now());
            outboxMapper.insert(e);
        }
    }

    @Override
    public Optional<Requisition> findById(String requisitionId) {
        return Optional.ofNullable(reqMapper.selectById(requisitionId)).map(this::toAggregate);
    }

    @Override
    public List<Requisition> findPage(int offset, int limit, String status, String keyword) {
        return reqMapper.selectList(Wrappers.<RequisitionEntity>lambdaQuery()
                        .eq(status != null && !status.isBlank(), RequisitionEntity::getStatus, status)
                        .and(keyword != null && !keyword.isBlank(), w -> w
                                .like(RequisitionEntity::getReqNo, keyword)
                                .or().like(RequisitionEntity::getRemark, keyword))
                        .orderByDesc(RequisitionEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toAggregate).toList();
    }

    @Override
    public long count(String status, String keyword) {
        return reqMapper.selectCount(Wrappers.<RequisitionEntity>lambdaQuery()
                .eq(status != null && !status.isBlank(), RequisitionEntity::getStatus, status)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(RequisitionEntity::getReqNo, keyword)
                        .or().like(RequisitionEntity::getRemark, keyword)));
    }

    private RequisitionEntity toEntity(Requisition req) {
        RequisitionEntity e = new RequisitionEntity();
        e.setRequisitionId(req.getRequisitionId());
        e.setReqNo(req.getReqNo());
        e.setSource(req.getSource());
        e.setStatus(req.getStatus().name());
        e.setCreatedBy(req.getCreatedBy());
        e.setRemark(req.getRemark());
        return e;
    }

    private ReqLineEntity toEntity(ReqLine line) {
        ReqLineEntity e = new ReqLineEntity();
        e.setLineId(line.getLineId());
        e.setRequisitionId(line.getRequisitionId());
        e.setSku(line.getSku());
        e.setQty(line.getQty());
        e.setSupplierId(line.getSupplierId());
        e.setConvertedQty(line.getConvertedQty());
        e.setRemark(line.getRemark());
        return e;
    }

    private Requisition toAggregate(RequisitionEntity e) {
        Requisition req = new Requisition(e.getRequisitionId(), e.getReqNo(), e.getSource(),
                e.getCreatedBy(), e.getRemark());
        req.loadStatus(RequisitionStatus.of(e.getStatus()));
        List<ReqLine> lines = lineMapper.selectList(Wrappers.<ReqLineEntity>lambdaQuery()
                        .eq(ReqLineEntity::getRequisitionId, e.getRequisitionId())
                        .orderByAsc(ReqLineEntity::getLineId))
                .stream().map(l -> {
                    ReqLine line = new ReqLine(l.getLineId(), l.getRequisitionId(), l.getSku(),
                            l.getQty(), l.getSupplierId(), l.getRemark());
                    line.loadConvertedQty(l.getConvertedQty());
                    return line;
                }).toList();
        req.loadLines(lines);
        return req;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
