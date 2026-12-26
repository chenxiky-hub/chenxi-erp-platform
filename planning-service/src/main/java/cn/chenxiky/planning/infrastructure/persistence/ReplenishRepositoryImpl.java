package cn.chenxiky.planning.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.planning.domain.event.ReplenishApprovedEvent;
import cn.chenxiky.planning.domain.model.ReplenishRequest;
import cn.chenxiky.planning.domain.model.ReplenishStatus;
import cn.chenxiky.planning.domain.repository.ReplenishRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 备货需求仓储实现：outbox 同事务。 */
@Repository
public class ReplenishRepositoryImpl implements ReplenishRepository {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final ReplenishMapper mapper;
    private final PlanningOutboxMapper outboxMapper;

    public ReplenishRepositoryImpl(ReplenishMapper mapper, PlanningOutboxMapper outboxMapper) {
        this.mapper = mapper;
        this.outboxMapper = outboxMapper;
    }

    @Override
    @Transactional
    public ReplenishRequest save(ReplenishRequest req) {
        ReplenishEntity row = toEntity(req);
        if (mapper.selectById(req.id()) == null) {
            row.setCreatedAt(now());
            mapper.insert(row);
        } else {
            row.setUpdatedAt(now());
            mapper.updateById(row);
        }
        for (DomainEvent event : req.pullEvents()) {
            PlanningOutboxEntity e = new PlanningOutboxEntity();
            e.setEventId(event.eventId());
            e.setAggregateId(req.id());
            e.setPayload(toPayload(event));
            e.setOccurredAt(now());
            outboxMapper.insert(e);
        }
        return req;
    }

    @Override
    public Optional<ReplenishRequest> findById(String reqId) {
        return Optional.ofNullable(mapper.selectById(reqId)).map(this::toAggregate);
    }

    @Override
    public Optional<ReplenishRequest> findByReqNo(String reqNo) {
        return Optional.ofNullable(mapper.selectOne(Wrappers.<ReplenishEntity>lambdaQuery()
                        .eq(ReplenishEntity::getReqNo, reqNo)))
                .map(this::toAggregate);
    }

    @Override
    public List<ReplenishRequest> findPage(int offset, int limit, ReplenishStatus status, String skuCode) {
        return mapper.selectList(Wrappers.<ReplenishEntity>lambdaQuery()
                        .eq(status != null, ReplenishEntity::getStatus, status == null ? null : status.name())
                        .eq(skuCode != null && !skuCode.isBlank(), ReplenishEntity::getSkuCode, skuCode)
                        .orderByDesc(ReplenishEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toAggregate).toList();
    }

    @Override
    public long count(ReplenishStatus status, String skuCode) {
        return mapper.selectCount(Wrappers.<ReplenishEntity>lambdaQuery()
                .eq(status != null, ReplenishEntity::getStatus, status == null ? null : status.name())
                .eq(skuCode != null && !skuCode.isBlank(), ReplenishEntity::getSkuCode, skuCode));
    }

    private String toPayload(DomainEvent event) {
        try {
            if (event instanceof ReplenishApprovedEvent ev) {
                return String.format(
                        "{\"topic\":\"planning.replenish.approved\",\"reqId\":\"%s\",\"reqNo\":\"%s\"," +
                                "\"skuCode\":\"%s\",\"warehouseId\":\"%s\",\"totalQty\":%d,\"estimatedCost\":%s}",
                        ev.reqId(), ev.reqNo(), ev.skuCode(), ev.warehouseId(),
                        ev.totalQty(), ev.estimatedCost().toPlainString());
            }
        } catch (Exception ignored) { }
        return "{}";
    }

    private ReplenishEntity toEntity(ReplenishRequest r) {
        ReplenishEntity e = new ReplenishEntity();
        e.setReqId(r.getReqId());
        e.setReqNo(r.getReqNo());
        e.setSkuCode(r.getSkuCode());
        e.setWarehouseId(r.getWarehouseId());
        e.setForecastQty(r.getForecastQty());
        e.setZFactor(r.getZFactor());
        e.setSuggestedQty(r.getSuggestedQty());
        e.setCurrentAvailable(r.getCurrentAvailable());
        e.setReorderPoint(r.getReorderPoint());
        e.setOtbBudget(r.getOtbBudget());
        e.setUnitCost(r.getUnitCost());
        e.setOtbPassed(r.isOtbPassed());
        e.setStatus(r.getStatus().name());
        e.setTotalQty(r.getTotalQty());
        e.setApprovalTicketId(r.getApprovalTicketId());
        e.setRemark(r.getRemark());
        e.setCreatedBy(r.getCreatedBy());
        return e;
    }

    private ReplenishRequest toAggregate(ReplenishEntity e) {
        ReplenishRequest r = new ReplenishRequest(e.getReqId(), e.getReqNo(), e.getSkuCode(),
                e.getWarehouseId(), e.getForecastQty(), e.getZFactor(), e.getCurrentAvailable(),
                e.getReorderPoint(), e.getUnitCost(), e.getCreatedBy(), null);
        r.loadStatus(ReplenishStatus.of(e.getStatus()));
        r.loadOtbPassed(Boolean.TRUE.equals(e.getOtbPassed()));
        r.loadTotalQty(e.getTotalQty());
        r.loadTicketId(e.getApprovalTicketId());
        r.loadRemark(e.getRemark());
        return r;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
