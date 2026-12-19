package cn.chenxiky.approval.infrastructure.persistence;

import cn.chenxiky.approval.domain.model.ApprovalFlowConfig;
import cn.chenxiky.approval.domain.repository.ApprovalFlowConfigRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

/** 审批流配置仓储实现。 */
@Repository
public class ApprovalFlowConfigRepositoryImpl implements ApprovalFlowConfigRepository {

    private final ApprovalFlowConfigMapper mapper;

    public ApprovalFlowConfigRepositoryImpl(ApprovalFlowConfigMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public ApprovalFlowConfig save(ApprovalFlowConfig config) {
        ApprovalFlowConfigEntity e = toEntity(config);
        if (mapper.selectById(config.getConfigId()) == null) {
            e.setCreatedAt(now());
            mapper.insert(e);
        } else {
            e.setUpdatedAt(now());
            mapper.updateById(e);
        }
        return config;
    }

    @Override
    public Optional<ApprovalFlowConfig> findByBizType(String bizType) {
        return Optional.ofNullable(mapper.selectOne(Wrappers.<ApprovalFlowConfigEntity>lambdaQuery()
                        .eq(ApprovalFlowConfigEntity::getBizType, bizType)))
                .map(this::toAggregate);
    }

    @Override
    public List<ApprovalFlowConfig> findAll() {
        return mapper.selectList(Wrappers.<ApprovalFlowConfigEntity>lambdaQuery()
                        .orderByAsc(ApprovalFlowConfigEntity::getBizType))
                .stream().map(this::toAggregate).toList();
    }

    private ApprovalFlowConfigEntity toEntity(ApprovalFlowConfig c) {
        ApprovalFlowConfigEntity e = new ApprovalFlowConfigEntity();
        e.setConfigId(c.getConfigId());
        e.setBizType(c.getBizType());
        e.setBizName(c.getBizName());
        e.setTicketPrefix(c.getTicketPrefix());
        e.setTiersJson(c.tiersToJson());
        e.setEnabled(c.isEnabled());
        e.setRemark(c.getRemark());
        e.setUpdatedBy(c.getUpdatedBy());
        return e;
    }

    private ApprovalFlowConfig toAggregate(ApprovalFlowConfigEntity e) {
        ApprovalFlowConfig c = new ApprovalFlowConfig(e.getConfigId(), e.getBizType(),
                e.getBizName(), e.getTicketPrefix(),
                Boolean.TRUE.equals(e.getEnabled()), e.getRemark());
        c.loadTiers(ApprovalFlowConfig.tiersFromJson(e.getTiersJson()));
        return c;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
