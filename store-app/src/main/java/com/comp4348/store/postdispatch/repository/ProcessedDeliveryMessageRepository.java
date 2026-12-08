package com.comp4348.store.postdispatch.repository;
import com.comp4348.store.postdispatch.domain.ProcessedDeliveryMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProcessedDeliveryMessageRepository extends JpaRepository<ProcessedDeliveryMessage, UUID> {
}
