package cn.chenxiky.order.domain.repository;

import cn.chenxiky.order.domain.model.Order;
import cn.chenxiky.order.domain.model.OrderStatus;

import java.util.List;
import java.util.Optional;

/** 订单仓储。 */
public interface OrderRepository {

    Order save(Order order);

    Optional<Order> findById(String orderId);

    Optional<Order> findByScOrderNo(String scOrderNo);

    Optional<Order> findByPlatformOrderNo(String platform, String platformOrderNo);

    List<Order> findPage(int offset, int limit, OrderStatus status,
                         String platform, String cleanStatus, String keyword);

    long count(OrderStatus status, String platform, String cleanStatus, String keyword);
}
