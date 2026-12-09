package cn.chenxiky.iam.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface OutboxJpaRepository extends JpaRepository<OutboxEntity, String> {

    /** 未发布且发生时间不晚于 now 的事件，按发生时间排序（防止未来事件被提前投递）。 */
    @Query("select o from OutboxEntity o where o.publishedAt is null and o.occurredAt <= :now order by o.occurredAt asc")
    List<OutboxEntity> findPending(@Param("now") Instant now);
}
