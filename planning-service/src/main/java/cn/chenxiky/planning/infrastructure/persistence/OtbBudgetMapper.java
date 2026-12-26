package cn.chenxiky.planning.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

@Mapper
public interface OtbBudgetMapper extends BaseMapper<OtbBudgetEntity> {

    /** 原子扣减预算（带余额校验），OTB 卡控防并发超扣。 */
    @Update("UPDATE sc_cxky_otb_budget SET used_amount = used_amount + #{amount}, updated_at = NOW() " +
            "WHERE period = #{period} AND category = #{category} AND status = 'ACTIVE' " +
            "AND budget_amount - used_amount >= #{amount}")
    int deductBudget(@Param("period") String period, @Param("category") String category,
                     @Param("amount") BigDecimal amount);

    /** 回滚预算（审批驳回时）。 */
    @Update("UPDATE sc_cxky_otb_budget SET used_amount = used_amount - #{amount}, updated_at = NOW() " +
            "WHERE period = #{period} AND category = #{category}")
    int refundBudget(@Param("period") String period, @Param("category") String category,
                     @Param("amount") BigDecimal amount);
}
