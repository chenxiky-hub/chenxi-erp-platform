package cn.chenxiky.approval.domain.repository;

import cn.chenxiky.approval.domain.model.ApprovalTicket;

import java.util.List;
import java.util.Optional;

/** 审批单仓储。 */
public interface ApprovalTicketRepository {

    ApprovalTicket save(ApprovalTicket ticket);

    Optional<ApprovalTicket> findById(String ticketId);

    /** 按业务单据找有效单（未终态）。 */
    Optional<ApprovalTicket> findActiveByBiz(String bizType, String bizId);

    /** 我的待办：当前节点角色命中操作人角色的单。 */
    List<ApprovalTicket> findPendingByRoles(java.util.Set<String> roles, int offset, int limit);

    long countPendingByRoles(java.util.Set<String> roles);

    List<ApprovalTicket> findPage(int offset, int limit, String status, String bizType);

    long count(String status, String bizType);
}
