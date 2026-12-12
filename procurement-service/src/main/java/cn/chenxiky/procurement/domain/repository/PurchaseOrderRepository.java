package cn.chenxiky.procurement.domain.repository;

import cn.chenxiky.procurement.domain.model.PoStatus;
import cn.chenxiky.procurement.domain.model.PurchaseOrder;

import java.util.List;
import java.util.Optional;

/** PO 仓储。 */
public interface PurchaseOrderRepository {

    PurchaseOrder save(PurchaseOrder po);

    Optional<PurchaseOrder> findById(String poId);

    Optional<PurchaseOrder> findByPoNo(String poNo);

    /** 分页 + 条件（supplierId / status / poNo 模糊）。 */
    List<PurchaseOrder> findPage(int offset, int limit, String supplierId, String status, String keyword);

    long count(String supplierId, String status, String keyword);
}
