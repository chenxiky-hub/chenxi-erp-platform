package cn.chenxiky.planning.domain.repository;

import cn.chenxiky.planning.domain.model.ReplenishRequest;
import cn.chenxiky.planning.domain.model.ReplenishStatus;

import java.util.List;
import java.util.Optional;

/** 备货需求仓储。 */
public interface ReplenishRepository {

    ReplenishRequest save(ReplenishRequest req);

    Optional<ReplenishRequest> findById(String reqId);

    Optional<ReplenishRequest> findByReqNo(String reqNo);

    List<ReplenishRequest> findPage(int offset, int limit, ReplenishStatus status, String skuCode);

    long count(ReplenishStatus status, String skuCode);
}
