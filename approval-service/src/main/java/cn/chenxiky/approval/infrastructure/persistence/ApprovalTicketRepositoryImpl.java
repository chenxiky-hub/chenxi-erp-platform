package cn.chenxiky.approval.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.approval.domain.event.TicketApprovedEvent;
import cn.chenxiky.approval.domain.event.TicketRejectedEvent;
import cn.chenxiky.approval.domain.model.ApprovalNode;
import cn.chenxiky.approval.domain.model.ApprovalTicket;
import cn.chenxiky.approval.domain.model.TicketStatus;
import cn.chenxiky.approval.domain.repository.ApprovalTicketRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** 审批单仓储实现：头表 + 节点表 + outbox 同事务。 */
@Repository
public class ApprovalTicketRepositoryImpl implements ApprovalTicketRepository {

    private final ApprovalTicketMapper ticketMapper;
    private final ApprovalNodeMapper nodeMapper;
    private final ApprovalOutboxMapper outboxMapper;

    public ApprovalTicketRepositoryImpl(ApprovalTicketMapper ticketMapper,
                                        ApprovalNodeMapper nodeMapper,
                                        ApprovalOutboxMapper outboxMapper) {
        this.ticketMapper = ticketMapper;
        this.nodeMapper = nodeMapper;
        this.outboxMapper = outboxMapper;
    }

    @Override
    @Transactional
    public ApprovalTicket save(ApprovalTicket ticket) {
        ApprovalTicketEntity row = toEntity(ticket);
        if (ticketMapper.selectById(ticket.id()) == null) {
            row.setCreatedAt(now());
            ticketMapper.insert(row);
        } else {
            row.setUpdatedAt(now());
            ticketMapper.updateById(row);
        }
        nodeMapper.delete(Wrappers.<ApprovalNodeEntity>lambdaQuery()
                .eq(ApprovalNodeEntity::getTicketId, ticket.id()));
        for (ApprovalNode node : ticket.getNodes()) {
            nodeMapper.insert(toEntity(ticket.id(), node));
        }
        flushEvents(ticket);
        return ticket;
    }

    private void flushEvents(ApprovalTicket ticket) {
        for (DomainEvent event : ticket.pullEvents()) {
            String topic;
            String biz;
            if (event instanceof TicketApprovedEvent e) {
                topic = "approval.approved";
                biz = String.format("\"nodeCount\":%d", e.nodeCount());
            } else if (event instanceof TicketRejectedEvent e) {
                topic = "approval.rejected";
                biz = String.format("\"reason\":\"%s\",\"rejectorId\":\"%s\"",
                        e.reason() == null ? "" : e.reason(), e.rejectorId() == null ? "" : e.rejectorId());
            } else {
                continue;
            }
            ApprovalOutboxEntity e = new ApprovalOutboxEntity();
            e.setEventId(UUID.randomUUID().toString());
            e.setAggregateId(ticket.id());
            e.setPayload(String.format(
                    "{\"topic\":\"%s\",\"ticketId\":\"%s\",\"bizType\":\"%s\",\"bizId\":\"%s\",\"bizNo\":\"%s\",%s}",
                    topic, ticket.getTicketId(), ticket.getBizType(), ticket.getBizId(),
                    ticket.getBizNo(), biz));
            e.setOccurredAt(now());
            outboxMapper.insert(e);
        }
    }

    @Override
    public Optional<ApprovalTicket> findById(String ticketId) {
        return Optional.ofNullable(ticketMapper.selectById(ticketId)).map(this::toAggregate);
    }

    @Override
    public Optional<ApprovalTicket> findActiveByBiz(String bizType, String bizId) {
        return Optional.ofNullable(ticketMapper.selectOne(Wrappers.<ApprovalTicketEntity>lambdaQuery()
                        .eq(ApprovalTicketEntity::getBizType, bizType)
                        .eq(ApprovalTicketEntity::getBizId, bizId)
                        .eq(ApprovalTicketEntity::getStatus, "PENDING")
                        .last("LIMIT 1")))
                .map(this::toAggregate);
    }

    @Override
    public List<ApprovalTicket> findPendingByRoles(Set<String> roles, int offset, int limit) {
        if (roles == null || roles.isEmpty()) return List.of();
        // PENDING 单 + 当前节点角色命中（两表 join 语义在内存过滤，量小可接受）
        List<ApprovalTicketEntity> pendings = ticketMapper.selectList(
                Wrappers.<ApprovalTicketEntity>lambdaQuery()
                        .eq(ApprovalTicketEntity::getStatus, "PENDING")
                        .orderByDesc(ApprovalTicketEntity::getCreatedAt)
                        .last("LIMIT 500"));
        List<ApprovalTicket> result = new ArrayList<>();
        for (ApprovalTicketEntity e : pendings) {
            ApprovalTicket t = toAggregate(e);
            ApprovalNode current = t.currentNode();
            if (current != null && roles.contains(current.getRequiredRole())) {
                result.add(t);
            }
            if (result.size() >= offset + limit) break;
        }
        return result.stream().skip(offset).limit(limit).toList();
    }

    @Override
    public long countPendingByRoles(Set<String> roles) {
        return findPendingByRoles(roles, 0, Integer.MAX_VALUE).size();
    }

    @Override
    public List<ApprovalTicket> findPage(int offset, int limit, String status, String bizType) {
        return ticketMapper.selectList(Wrappers.<ApprovalTicketEntity>lambdaQuery()
                        .eq(status != null && !status.isBlank(), ApprovalTicketEntity::getStatus, status)
                        .eq(bizType != null && !bizType.isBlank(), ApprovalTicketEntity::getBizType, bizType)
                        .orderByDesc(ApprovalTicketEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toAggregate).toList();
    }

    @Override
    public long count(String status, String bizType) {
        return ticketMapper.selectCount(Wrappers.<ApprovalTicketEntity>lambdaQuery()
                .eq(status != null && !status.isBlank(), ApprovalTicketEntity::getStatus, status)
                .eq(bizType != null && !bizType.isBlank(), ApprovalTicketEntity::getBizType, bizType));
    }

    private ApprovalTicketEntity toEntity(ApprovalTicket t) {
        ApprovalTicketEntity e = new ApprovalTicketEntity();
        e.setTicketId(t.getTicketId());
        e.setBizType(t.getBizType());
        e.setBizId(t.getBizId());
        e.setBizNo(t.getBizNo());
        e.setAmount(t.getAmount());
        e.setCurrency(t.getCurrency());
        e.setSubmitterId(t.getSubmitterId());
        e.setSummary(t.getSummary());
        e.setNodeIndex(t.getNodeIndex());
        e.setStatus(t.getStatus().name());
        return e;
    }

    private ApprovalNodeEntity toEntity(String ticketId, ApprovalNode n) {
        ApprovalNodeEntity e = new ApprovalNodeEntity();
        e.setNodeId("node-" + UUID.randomUUID());
        e.setTicketId(ticketId);
        e.setSeq(n.getSeq());
        e.setRequiredRole(n.getRequiredRole());
        e.setApproverId(n.getApproverId());
        e.setAction(n.getAction() == null ? null : n.getAction().name());
        e.setComment(n.getComment());
        e.setActedAt(n.getActedAt() == null ? null
                : LocalDateTime.ofInstant(n.getActedAt(), ZoneOffset.UTC));
        return e;
    }

    private ApprovalTicket toAggregate(ApprovalTicketEntity e) {
        List<ApprovalNode> nodes = nodeMapper.selectList(Wrappers.<ApprovalNodeEntity>lambdaQuery()
                        .eq(ApprovalNodeEntity::getTicketId, e.getTicketId())
                        .orderByAsc(ApprovalNodeEntity::getSeq))
                .stream().map(n -> {
                    ApprovalNode node = new ApprovalNode(n.getSeq(), n.getRequiredRole());
                    node.loadActed(n.getApproverId(), n.getAction(), n.getComment(),
                            n.getActedAt() == null ? null : n.getActedAt().toInstant(ZoneOffset.UTC));
                    return node;
                }).toList();
        ApprovalTicket t = new ApprovalTicket(e.getTicketId(), e.getBizType(), e.getBizId(),
                e.getBizNo(), e.getAmount(), e.getCurrency(), e.getSubmitterId(),
                e.getSummary(), nodes);
        t.loadStatus(TicketStatus.of(e.getStatus()));
        t.loadNodeIndex(e.getNodeIndex() == null ? 0 : e.getNodeIndex());
        return t;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
