package cn.chenxiky.order.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.order.domain.event.OrderCancelledEvent;
import cn.chenxiky.order.domain.event.OrderCreatedEvent;
import cn.chenxiky.order.domain.event.OrderPaidEvent;
import cn.chenxiky.order.domain.model.Order;
import cn.chenxiky.order.domain.model.OrderLine;
import cn.chenxiky.order.domain.model.OrderStatus;
import cn.chenxiky.order.domain.repository.OrderRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 订单仓储实现：主表 + 行项 + outbox 同事务。 */
@Repository
public class OrderRepositoryImpl implements OrderRepository {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final OrderMapper orderMapper;
    private final OrderLineMapper lineMapper;
    private final OrderOutboxMapper outboxMapper;

    public OrderRepositoryImpl(OrderMapper orderMapper, OrderLineMapper lineMapper,
                               OrderOutboxMapper outboxMapper) {
        this.orderMapper = orderMapper;
        this.lineMapper = lineMapper;
        this.outboxMapper = outboxMapper;
    }

    @Override
    @Transactional
    public Order save(Order order) {
        OrderEntity row = toEntity(order);
        if (orderMapper.selectById(order.id()) == null) {
            row.setCreatedAt(now());
            orderMapper.insert(row);
        } else {
            row.setUpdatedAt(now());
            orderMapper.updateById(row);
        }
        // 行项：全删全插（简化，行项量小）
        lineMapper.delete(Wrappers.<OrderLineEntity>lambdaQuery()
                .eq(OrderLineEntity::getOrderId, order.id()));
        for (OrderLine line : order.getLines()) {
            lineMapper.insert(toLineEntity(line));
        }
        for (DomainEvent event : order.pullEvents()) {
            OrderOutboxEntity e = new OrderOutboxEntity();
            e.setEventId(event.eventId());
            e.setAggregateId(order.id());
            e.setPayload(toPayload(event));
            e.setOccurredAt(now());
            outboxMapper.insert(e);
        }
        return order;
    }

    @Override
    public Optional<Order> findById(String orderId) {
        return Optional.ofNullable(orderMapper.selectById(orderId)).map(this::toAggregate);
    }

    @Override
    public Optional<Order> findByScOrderNo(String scOrderNo) {
        return Optional.ofNullable(orderMapper.selectOne(Wrappers.<OrderEntity>lambdaQuery()
                        .eq(OrderEntity::getScOrderNo, scOrderNo)))
                .map(this::toAggregate);
    }

    @Override
    public Optional<Order> findByPlatformOrderNo(String platform, String platformOrderNo) {
        return Optional.ofNullable(orderMapper.selectOne(Wrappers.<OrderEntity>lambdaQuery()
                        .eq(OrderEntity::getPlatform, platform)
                        .eq(OrderEntity::getPlatformOrderNo, platformOrderNo)))
                .map(this::toAggregate);
    }

    @Override
    public List<Order> findPage(int offset, int limit, OrderStatus status,
                                String platform, String cleanStatus, String keyword) {
        return orderMapper.selectList(Wrappers.<OrderEntity>lambdaQuery()
                        .eq(status != null, OrderEntity::getStatus, status == null ? null : status.name())
                        .eq(platform != null && !platform.isBlank(), OrderEntity::getPlatform, platform)
                        .eq(cleanStatus != null && !cleanStatus.isBlank(), OrderEntity::getCleanStatus, cleanStatus)
                        .and(keyword != null && !keyword.isBlank(), w -> w
                                .like(OrderEntity::getScOrderNo, keyword)
                                .or().like(OrderEntity::getPlatformOrderNo, keyword)
                                .or().like(OrderEntity::getBuyerName, keyword))
                        .orderByDesc(OrderEntity::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toAggregate).toList();
    }

    @Override
    public long count(OrderStatus status, String platform, String cleanStatus, String keyword) {
        return orderMapper.selectCount(Wrappers.<OrderEntity>lambdaQuery()
                .eq(status != null, OrderEntity::getStatus, status == null ? null : status.name())
                .eq(platform != null && !platform.isBlank(), OrderEntity::getPlatform, platform)
                .eq(cleanStatus != null && !cleanStatus.isBlank(), OrderEntity::getCleanStatus, cleanStatus)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(OrderEntity::getScOrderNo, keyword)
                        .or().like(OrderEntity::getPlatformOrderNo, keyword)
                        .or().like(OrderEntity::getBuyerName, keyword)));
    }

    private String toPayload(DomainEvent event) {
        try {
            if (event instanceof OrderPaidEvent ev) {
                return String.format(
                        "{\"topic\":\"order.paid\",\"orderId\":\"%s\",\"scOrderNo\":\"%s\"," +
                                "\"platform\":\"%s\",\"totalAmount\":%s,\"currency\":\"%s\",\"lineCount\":%d}",
                        ev.orderId(), ev.scOrderNo(), ev.platform(),
                        ev.totalAmount().toPlainString(), ev.currency(), ev.lines().size());
            }
            if (event instanceof OrderCancelledEvent ev) {
                return String.format(
                        "{\"topic\":\"order.cancelled\",\"orderId\":\"%s\",\"scOrderNo\":\"%s\",\"reason\":\"%s\"}",
                        ev.orderId(), ev.scOrderNo(), ev.reason() == null ? "" : ev.reason());
            }
            if (event instanceof OrderCreatedEvent ev) {
                return String.format(
                        "{\"topic\":\"order.created\",\"orderId\":\"%s\",\"scOrderNo\":\"%s\",\"platform\":\"%s\"}",
                        ev.orderId(), ev.scOrderNo(), ev.platform());
            }
        } catch (Exception ignored) { }
        return "{}";
    }

    private OrderEntity toEntity(Order o) {
        OrderEntity e = new OrderEntity();
        e.setOrderId(o.getOrderId());
        e.setScOrderNo(o.getScOrderNo());
        e.setPlatformOrderNo(o.getPlatformOrderNo());
        e.setShopId(o.getShopId());
        e.setPlatform(o.getPlatform());
        e.setStatus(o.getStatus().name());
        e.setBuyerName(o.getBuyerName());
        e.setBuyerPhone(o.getBuyerPhone());
        e.setCountry(o.getCountry());
        e.setState(o.getState());
        e.setCity(o.getCity());
        e.setAddress(o.getAddress());
        e.setPostalCode(o.getPostalCode());
        e.setCurrency(o.getCurrency());
        e.setTotalAmount(o.getTotalAmount());
        e.setCleanStatus(o.getCleanStatus());
        e.setDirtyReason(o.getDirtyReason());
        e.setPaidAt(o.getPaidAt() == null ? null : LocalDateTime.ofInstant(o.getPaidAt(), ZoneOffset.UTC));
        e.setCancelledAt(o.getCancelledAt() == null ? null : LocalDateTime.ofInstant(o.getCancelledAt(), ZoneOffset.UTC));
        e.setRemark(o.getRemark());
        return e;
    }

    private OrderLineEntity toLineEntity(OrderLine l) {
        OrderLineEntity e = new OrderLineEntity();
        e.setLineId(l.getLineId());
        e.setOrderId(l.getOrderId());
        e.setSkuCode(l.getSkuCode());
        e.setPlatformSku(l.getPlatformSku());
        e.setQty(l.getQty());
        e.setUnitPrice(l.getUnitPrice());
        e.setLineAmount(l.lineAmount());
        e.setCreatedAt(now());
        return e;
    }

    private Order toAggregate(OrderEntity e) {
        Order o = new Order(e.getOrderId(), e.getScOrderNo(), e.getPlatformOrderNo(),
                e.getShopId(), e.getPlatform(), e.getCurrency(), e.getRemark());
        o.loadStatus(OrderStatus.of(e.getStatus()));
        o.loadAddress(e.getBuyerName(), e.getBuyerPhone(), e.getCountry(),
                e.getState(), e.getCity(), e.getAddress(), e.getPostalCode());
        o.loadCleanInfo(e.getCleanStatus(), e.getDirtyReason());
        o.loadPaidAt(e.getPaidAt() == null ? null : e.getPaidAt().toInstant(ZoneOffset.UTC));
        o.loadCancelledAt(e.getCancelledAt() == null ? null : e.getCancelledAt().toInstant(ZoneOffset.UTC));
        List<OrderLine> lines = new ArrayList<>();
        for (OrderLineEntity le : lineMapper.selectList(Wrappers.<OrderLineEntity>lambdaQuery()
                .eq(OrderLineEntity::getOrderId, e.getOrderId()))) {
            lines.add(new OrderLine(le.getLineId(), le.getOrderId(), le.getSkuCode(),
                    le.getPlatformSku(), le.getQty(), le.getUnitPrice()));
        }
        o.loadLines(lines);
        return o;
    }

    private static LocalDateTime now() { return LocalDateTime.now(ZoneOffset.UTC); }
}
