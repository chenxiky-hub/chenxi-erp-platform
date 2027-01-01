package cn.chenxiky.reverse.infrastructure.persistence;

import cn.chenxiky.reverse.domain.model.ReturnOrder;
import cn.chenxiky.reverse.domain.model.ReturnStatus;
import cn.chenxiky.reverse.domain.model.ReturnType;
import cn.chenxiky.reverse.domain.repository.ReverseRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 退货单仓储实现（MyBatis-Plus 适配）。 */
@Repository
public class ReverseRepositoryImpl implements ReverseRepository {

    private final ReturnOrderMapper mapper;

    public ReverseRepositoryImpl(ReturnOrderMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public ReturnOrder save(ReturnOrder order) {
        ReturnOrderEntity e = toEntity(order);
        if (mapper.selectById(order.getReturnId()) == null) {
            e.setCreatedAt(LocalDateTime.now());
            e.setUpdatedAt(LocalDateTime.now());
            mapper.insert(e);
        } else {
            e.setUpdatedAt(LocalDateTime.now());
            mapper.updateById(e);
        }
        return order;
    }

    @Override
    public Optional<ReturnOrder> findById(String returnId) {
        ReturnOrderEntity e = mapper.selectById(returnId);
        return e == null ? Optional.empty() : Optional.of(toDomain(e));
    }

    @Override
    public List<ReturnOrder> findPage(int offset, int limit, String status, String scOrderNo) {
        LambdaQueryWrapper<ReturnOrderEntity> w = new LambdaQueryWrapper<ReturnOrderEntity>()
                .eq(status != null && !status.isBlank(), ReturnOrderEntity::getStatus, status)
                .eq(scOrderNo != null && !scOrderNo.isBlank(), ReturnOrderEntity::getScOrderNo, scOrderNo)
                .orderByDesc(ReturnOrderEntity::getCreatedAt);
        int pageNum = Math.max(1, offset / Math.max(1, limit) + 1);
        return mapper.selectPage(new Page<>(pageNum, limit), w).getRecords()
                .stream().map(ReverseRepositoryImpl::toDomain).toList();
    }

    @Override
    public long count(String status, String scOrderNo) {
        return mapper.selectCount(new LambdaQueryWrapper<ReturnOrderEntity>()
                .eq(status != null && !status.isBlank(), ReturnOrderEntity::getStatus, status)
                .eq(scOrderNo != null && !scOrderNo.isBlank(), ReturnOrderEntity::getScOrderNo, scOrderNo));
    }

    private static ReturnOrder toDomain(ReturnOrderEntity e) {
        return new ReturnOrder(e.getReturnId(), e.getReturnNo(), ReturnType.valueOf(e.getReturnType()),
                e.getScOrderNo(), e.getPlatform(), e.getSkuCode(), e.getQty(), e.getAmount(),
                e.getCurrency(), e.getReason(), ReturnStatus.valueOf(e.getStatus()),
                e.getApprovalId(), e.getTrackingNo(), e.getReshipNo(), e.getRemark());
    }

    private static ReturnOrderEntity toEntity(ReturnOrder o) {
        ReturnOrderEntity e = new ReturnOrderEntity();
        e.setReturnId(o.getReturnId());
        e.setReturnNo(o.getReturnNo());
        e.setReturnType(o.getType().name());
        e.setScOrderNo(o.getScOrderNo());
        e.setPlatform(o.getPlatform());
        e.setSkuCode(o.getSkuCode());
        e.setQty(o.getQty());
        e.setAmount(o.getAmount());
        e.setCurrency(o.getCurrency());
        e.setReason(o.getReason());
        e.setStatus(o.getStatus().name());
        e.setApprovalId(o.getApprovalId());
        e.setTrackingNo(o.getTrackingNo());
        e.setReshipNo(o.getReshipNo());
        e.setRemark(o.getRemark());
        return e;
    }
}
