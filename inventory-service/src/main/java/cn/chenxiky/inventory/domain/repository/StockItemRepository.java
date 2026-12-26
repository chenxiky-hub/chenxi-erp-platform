package cn.chenxiky.inventory.domain.repository;

import cn.chenxiky.inventory.domain.model.StockItem;

import java.util.List;
import java.util.Optional;

/** 库存仓储。 */
public interface StockItemRepository {

    StockItem save(StockItem item);

    Optional<StockItem> findById(String itemId);

    Optional<StockItem> findBySkuAndWarehouse(String skuCode, String warehouseId);

    List<StockItem> findPage(int offset, int limit, String skuCode, String warehouseId);

    long count(String skuCode, String warehouseId);

    /** 幂等键是否已存在（防重放）。 */
    boolean existsIdempotencyKey(String idempotencyKey);
}
