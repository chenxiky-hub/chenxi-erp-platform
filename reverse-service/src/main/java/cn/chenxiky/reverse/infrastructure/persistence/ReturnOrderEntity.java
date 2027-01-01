package cn.chenxiky.reverse.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 退货单持久化实体。 */
@Data
@TableName("sc_cxky_return_order")
public class ReturnOrderEntity {

    @TableId(type = IdType.INPUT)
    private String returnId;
    private String returnNo;
    private String returnType;
    private String scOrderNo;
    private String platform;
    private String skuCode;
    private Integer qty;
    private BigDecimal amount;
    private String currency;
    private String reason;
    private String status;
    private String approvalId;
    private String trackingNo;
    private String reshipNo;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
