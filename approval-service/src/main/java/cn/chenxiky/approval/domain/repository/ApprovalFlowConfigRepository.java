package cn.chenxiky.approval.domain.repository;

import cn.chenxiky.approval.domain.model.ApprovalFlowConfig;

import java.util.List;
import java.util.Optional;

/** 审批流配置仓储。 */
public interface ApprovalFlowConfigRepository {

    ApprovalFlowConfig save(ApprovalFlowConfig config);

    Optional<ApprovalFlowConfig> findByBizType(String bizType);

    List<ApprovalFlowConfig> findAll();
}
