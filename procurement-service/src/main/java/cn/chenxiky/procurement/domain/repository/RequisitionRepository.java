package cn.chenxiky.procurement.domain.repository;

import cn.chenxiky.procurement.domain.model.Requisition;
import cn.chenxiky.procurement.domain.model.RequisitionStatus;

import java.util.List;
import java.util.Optional;

/** 备货需求仓储。 */
public interface RequisitionRepository {

    Requisition save(Requisition req);

    Optional<Requisition> findById(String requisitionId);

    List<Requisition> findPage(int offset, int limit, String status, String keyword);

    long count(String status, String keyword);
}
