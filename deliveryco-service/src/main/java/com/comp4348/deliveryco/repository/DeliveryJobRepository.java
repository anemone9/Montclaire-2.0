package com.comp4348.deliveryco.repository;
import com.comp4348.deliveryco.domain.DeliveryJob;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
public interface DeliveryJobRepository extends JpaRepository<DeliveryJob,Long> {
    List<DeliveryJob> findTop20ByFinishedFalseAndNextStageAtLessThanEqualOrderByNextStageAtAsc(Instant now);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select d from DeliveryJob d where d.orderId=:id")
    Optional<DeliveryJob> lock(@Param("id") Long id);
}
