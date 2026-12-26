package cn.chenxiky.inventory.domain.model;

/**
 * 库存动作：口径迁移的六种合法方向 + 入库/出库。
 * 占用/释放/锁定/解锁是口径间转移（总量不变），入库/出库是总量增减。
 */
public enum MovementType {
    /** 入库：available += n（采购到货、退货入库） */
    INBOUND,
    /** 出库：occupied -= n（拣货出库，占用释放且总量减少） */
    OUTBOUND,
    /** 占用：available -= n, occupied += n（订单分配） */
    OCCUPY,
    /** 释放：occupied -= n, available += n（订单取消） */
    RELEASE,
    /** 锁定：available -= n, locked += n（巡检/冻结） */
    LOCK,
    /** 解锁：locked -= n, available += n */
    UNLOCK,
    /** 调整：直接修正某口径（账实差异调整，需审计） */
    ADJUST,
    /** 在途到货转换：inbound -= n, available += n（采购收货） */
    INBOUND_ARRIVE
}
