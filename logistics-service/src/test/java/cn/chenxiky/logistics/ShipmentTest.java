package cn.chenxiky.logistics;

import cn.chenxiky.logistics.domain.event.FeeReconciledEvent;
import cn.chenxiky.logistics.domain.event.TrackingExceptionEvent;
import cn.chenxiky.logistics.domain.model.Shipment;
import cn.chenxiky.logistics.domain.model.ShipmentStatus;
import cn.chenxiky.logistics.domain.model.TrackNodeStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 运单聚合测试：状态机 / 面单 / 轨迹推进 / 异常旁路 / 运费三段。
 */
class ShipmentTest {

    private Shipment newShipment() {
        return new Shipment("shp-1", "SHP20261226-000001", "OB20261226-000001",
                "TRK123456789", "SC20261226-000001", "wh-01", "US", "UPS", "STANDARD", null);
    }

    @Test
    void fullLifecycle_labelTrackDelivered() {
        Shipment s = newShipment();
        assertEquals(ShipmentStatus.CREATED, s.getStatus());

        s.label("https://label.ups.com/TRK123456789.pdf");
        assertEquals(ShipmentStatus.LABELED, s.getStatus());
        assertNotNull(s.getLabelUrl());

        s.track(TrackNodeStatus.PICKED_UP, "已揽收", "Shenzhen CN", Instant.now());
        assertEquals(ShipmentStatus.IN_TRANSIT, s.getStatus());

        s.track(TrackNodeStatus.CUSTOMS, "清关中", "US LAX", Instant.now());
        s.track(TrackNodeStatus.OUT_FOR_DELIVERY, "派送中", "Los Angeles", Instant.now());
        s.track(TrackNodeStatus.DELIVERED, "已签收", "Los Angeles", Instant.now());
        assertEquals(ShipmentStatus.DELIVERED, s.getStatus());
        assertNotNull(s.getDeliveredAt());
    }

    @Test
    void label_requiresUrl() {
        Shipment s = newShipment();
        assertThrows(IllegalArgumentException.class, () -> s.label(null));
        assertThrows(IllegalArgumentException.class, () -> s.label(" "));
    }

    @Test
    void track_beforeLabel_rejected() {
        Shipment s = newShipment();
        assertThrows(IllegalStateException.class,
                () -> s.track(TrackNodeStatus.PICKED_UP, "x", "y", Instant.now()),
                "未出面单不可上网");
    }

    @Test
    void track_afterDelivered_rejected() {
        Shipment s = newShipment();
        s.label("http://l");
        s.track(TrackNodeStatus.DELIVERED, "签收", "US", Instant.now());
        assertThrows(IllegalStateException.class,
                () -> s.track(TrackNodeStatus.IN_TRANSIT, "x", "y", Instant.now()),
                "终态运单拒绝后续轨迹");
    }

    @Test
    void trackException_goesSideline_publishesEvent() {
        Shipment s = newShipment();
        s.label("http://l");
        s.track(TrackNodeStatus.PICKED_UP, "揽收", "CN", Instant.now());
        s.track(TrackNodeStatus.EXCEPTION, "包裹破损", "US", Instant.now());

        assertEquals(ShipmentStatus.EXCEPTION, s.getStatus());
        assertEquals(1, s.pullEvents().stream()
                .filter(e -> e instanceof TrackingExceptionEvent).count());

        // 恢复：下一正常节点回主干
        s.track(TrackNodeStatus.IN_TRANSIT, "已更换包装继续运输", "US", Instant.now());
        assertEquals(ShipmentStatus.IN_TRANSIT, s.getStatus());
        assertNull(s.getExceptionCode(), "恢复后异常信息清空");
    }

    @Test
    void manualException_publishesEvent() {
        Shipment s = newShipment();
        s.label("http://l");
        s.markException("STALLED", "72 小时无轨迹更新");
        assertEquals(ShipmentStatus.EXCEPTION, s.getStatus());
        assertEquals("STALLED", s.getExceptionCode());
        assertEquals(1, s.pullEvents().size());
    }

    @Test
    void delivered_cannotMarkException() {
        Shipment s = newShipment();
        s.label("http://l");
        s.track(TrackNodeStatus.DELIVERED, "签收", "US", Instant.now());
        assertThrows(IllegalStateException.class,
                () -> s.markException("LOST", "x"), "已签收不可标异常");
    }

    @Test
    void feeThreeStages_reconcileDiff() {
        Shipment s = newShipment();
        s.setEstimatedFee(new BigDecimal("12.50"));   // 预估
        s.label("http://l");
        s.track(TrackNodeStatus.PICKED_UP, "揽收", "CN", Instant.now());
        s.setActualFee(new BigDecimal("13.20"));      // 实际
        s.reconcile(new BigDecimal("13.20"), null);   // 对账一致

        assertEquals(0, s.getReconciledFee().compareTo(new BigDecimal("13.20")));
        var events = s.pullEvents();
        assertEquals(1, events.stream()
                .filter(e -> e instanceof FeeReconciledEvent).count());
        FeeReconciledEvent ev = (FeeReconciledEvent) events.get(0);
        assertEquals(0, ev.diff().compareTo(BigDecimal.ZERO), "对账一致差异为 0");
        assertEquals(0, ((BigDecimal) s.feeView().get("diff")).compareTo(BigDecimal.ZERO));
    }

    @Test
    void reconcile_withoutActual_rejected() {
        Shipment s = newShipment();
        s.setEstimatedFee(new BigDecimal("12.00"));
        s.label("http://l");
        assertThrows(IllegalStateException.class,
                () -> s.reconcile(new BigDecimal("12.00"), null),
                "无实际运费不可对账");
    }

    @Test
    void actualFee_beforeLabel_rejected() {
        Shipment s = newShipment();
        assertThrows(IllegalStateException.class,
                () -> s.setActualFee(new BigDecimal("10.00")),
                "CREATED 不可录实际运费");
    }

    @Test
    void trackingNo_immutable_identity() {
        Shipment s = newShipment();
        assertEquals("TRK123456789", s.getTrackingNo());
        // trackingNo final，编译期不可变——运行期断言衔接键稳定
        assertEquals("OB20261226-000001", s.getOutboundNo());
    }

    @Test
    void invalidConstruction_rejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new Shipment("s", "N", "", "TRK", "SC", "wh", "US", "UPS", null, null),
                "出库单号必填");
        assertThrows(IllegalArgumentException.class,
                () -> new Shipment("s", "N", "OB", "", "SC", "wh", "US", "UPS", null, null),
                "trackingNo 必填");
        assertThrows(IllegalArgumentException.class,
                () -> new Shipment("s", "N", "OB", "TRK", "SC", "wh", "US", "", null, null),
                "物流商必填");
    }
}
