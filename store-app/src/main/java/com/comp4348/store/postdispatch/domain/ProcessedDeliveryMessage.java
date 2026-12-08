package com.comp4348.store.postdispatch.domain;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;
@Entity
@Table(name = "delivery_processed_message")
public class ProcessedDeliveryMessage {
    @Id
    private UUID messageId;
    @Column (nullable = false)
    private Long orderId;
    @Column (nullable = false)
    private Instant processedAt;

    protected ProcessedDeliveryMessage() {}

    public ProcessedDeliveryMessage(UUID messageId, Long orderId) {
        this.messageId = messageId;
        this.orderId = orderId;
        this.processedAt = Instant.now();
    }

    public UUID getMessageId() {
        return messageId;
    }
}
