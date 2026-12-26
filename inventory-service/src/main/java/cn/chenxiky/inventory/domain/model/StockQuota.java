package cn.chenxiky.inventory.domain.model;

/**
 * 库存四口径。
 * 唯一权威定义在库存域（设计文档：收敛 IFS/warehouse/FMS 五套口径为一套）。
 */
public enum StockQuota {
    /** 可用：可被新订单占用的量 */
    AVAILABLE,
    /** 在途：采购已下单未到货 */
    INBOUND,
    /** 占用：订单已分配未出库 */
    OCCUPIED,
    /** 锁定：巡检/质检/冻结，业务不可用 */
    LOCKED
}
