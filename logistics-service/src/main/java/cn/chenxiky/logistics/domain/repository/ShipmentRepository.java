package cn.chenxiky.logistics.domain.repository;

import cn.chenxiky.logistics.domain.model.Shipment;
import cn.chenxiky.logistics.domain.model.ShipmentStatus;

import java.util.List;
import java.util.Optional;

/** 运单仓储。 */
public interface ShipmentRepository {

    Shipment save(Shipment shipment);

    Optional<Shipment> findById(String shipmentId);

    Optional<Shipment> findByTrackingNo(String trackingNo);

    Optional<Shipment> findByOutboundNo(String outboundNo);

    List<Shipment> findPage(int offset, int limit, ShipmentStatus status,
                            String carrierCode, String keyword);

    long count(ShipmentStatus status, String carrierCode, String keyword);
}
