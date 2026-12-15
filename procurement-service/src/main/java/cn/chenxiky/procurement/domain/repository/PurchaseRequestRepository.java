package cn.chenxiky.procurement.domain.repository;

import cn.chenxiky.procurement.domain.model.PurchaseRequest;

import java.util.List;
import java.util.Optional;

/** 请购单仓储。 */
public interface PurchaseRequestRepository {

    PurchaseRequest save(PurchaseRequest pr);

    Optional<PurchaseRequest> findById(String prId);

    List<PurchaseRequest> findPage(int offset, int limit, String status, String keyword);

    long count(String status, String keyword);
}
