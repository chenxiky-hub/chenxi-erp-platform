package cn.chenxiky.fulfillment.domain.repository;

import cn.chenxiky.fulfillment.domain.model.OutboundOrder;
import cn.chenxiky.fulfillment.domain.model.OutboundStatus;

import java.util.List;
import java.util.Optional;

/** 出库单仓储。 */
public interface OutboundRepository {

    OutboundOrder save(OutboundOrder order);

    Optional<OutboundOrder> findById(String outboundId);

    Optional<OutboundOrder> findByOrderId(String orderId);

    List<OutboundOrder> findPage(int offset, int limit, OutboundStatus status,
                                 String warehouseId, String keyword);

    long count(OutboundStatus status, String warehouseId, String keyword);
}
