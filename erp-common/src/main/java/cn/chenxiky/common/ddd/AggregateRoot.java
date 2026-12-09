package cn.chenxiky.common.ddd;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 聚合根基类：维护领域事件列表，供 outbox 在事务提交时一并落库。
 *
 * <p>设计意图（对应方案 3 章）：
 * 领域事件在聚合内部产生，不在这里直接发 MQ；由 application 层在事务内
 * 把事件写入 outbox，提交后由投递器发出——保证"业务数据 + 事件"原子性。
 */
public abstract class AggregateRoot<ID> {

    private final List<DomainEvent> domainEvents = new ArrayList<>();

    public abstract ID id();

    protected void registerEvent(DomainEvent event) {
        this.domainEvents.add(event);
    }

    public List<DomainEvent> pullEvents() {
        List<DomainEvent> copy = List.copyOf(domainEvents);
        domainEvents.clear();
        return copy;
    }

    public List<DomainEvent> peekEvents() {
        return Collections.unmodifiableList(domainEvents);
    }
}
