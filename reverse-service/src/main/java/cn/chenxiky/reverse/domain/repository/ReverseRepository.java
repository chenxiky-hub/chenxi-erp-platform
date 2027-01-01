package cn.chenxiky.reverse.domain.repository;

import cn.chenxiky.reverse.domain.model.ReturnOrder;

import java.util.List;
import java.util.Optional;

/** 退货单仓储（领域侧接口，持久化在 infrastructure 适配）。 */
public interface ReverseRepository {

    ReturnOrder save(ReturnOrder order);

    Optional<ReturnOrder> findById(String returnId);

    /** 分页查询（status / scOrderNo 可选过滤）。 */
    List<ReturnOrder> findPage(int offset, int limit, String status, String scOrderNo);

    long count(String status, String scOrderNo);
}
