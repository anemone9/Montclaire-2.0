package com.comp4348.store.paymentdispatch.repository;
import com.comp4348.store.paymentdispatch.domain.ProcessingTask;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import java.time.Instant;
import java.util.*;
public interface ProcessingTaskRepository extends JpaRepository<ProcessingTask, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select t from ProcessingTask t where t.orderId=:id")
    Optional<ProcessingTask> lock(@Param("id") Long id);
    @Query("select t.orderId from ProcessingTask t where t.phase not in :excluded and t.nextAttemptAt<=:now and (t.leaseUntil is null or t.leaseUntil<:now) order by t.nextAttemptAt, t.orderId")
    List<Long> findDue(@Param("now") Instant now, @Param("excluded") List<ProcessingTask.Phase> excluded, Pageable page);
    default List<Long> due(Instant now, Pageable page) { return findDue(now, List.of(ProcessingTask.Phase.DONE, ProcessingTask.Phase.BLOCKED), page); }
}
