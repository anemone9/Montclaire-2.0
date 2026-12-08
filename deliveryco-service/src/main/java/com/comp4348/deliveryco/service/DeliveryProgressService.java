package com.comp4348.deliveryco.service;
import com.comp4348.common.events.DeliveryStatusEvent;
import com.comp4348.common.messaging.RabbitConstants;
import com.comp4348.deliveryco.repository.DeliveryJobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.slf4j.*;
import java.time.Instant;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
@Service @ConditionalOnProperty(name="simulation.progress-enabled",havingValue="true",matchIfMissing=true)
public class DeliveryProgressService {
    private static final Logger log=LoggerFactory.getLogger(DeliveryProgressService.class);
    private final DeliveryJobRepository jobs;
    private final RabbitTemplate rabbit;
    private final long stageDelay;
    public DeliveryProgressService(DeliveryJobRepository jobs,RabbitTemplate rabbit,@Value("${simulation.stage-delay-seconds:5}") long delay) {
        this.jobs=jobs; this.rabbit=rabbit; if(delay<0) throw new IllegalArgumentException("Invalid stage delay"); stageDelay=delay;
    }

    /**
     * Demo/admin only: re-publishes a stage event for an order using the exact
     * same deterministic messageId formula tick() uses -- if that stage was
     * already published once, this reproduces the identical messageId, so
     * store-app's DeliveryStatusListener should see it as a duplicate and
     * skip it. That's the "duplicate message -> idempotent handling" failure
     * scenario, triggerable on demand instead of waiting for a real redelivery.
     */
    public void replay(Long orderId, DeliveryStatusEvent.Stage stage) {
        var job = jobs.findById(orderId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "No delivery job for order " + orderId));
        UUID id = UUID.nameUUIDFromBytes(("delivery:"+orderId+":"+stage).getBytes(StandardCharsets.UTF_8));
        boolean lost = stage.ordinal()==job.getLostStage();
        var event = new DeliveryStatusEvent(id, orderId, stage, lost, Instant.now());
        log.info("DELIVERY replay (duplicate-message demo) order={} stage={} messageId={}", orderId, stage, id);
        rabbit.convertAndSend(RabbitConstants.STORE_EVENTS_EXCHANGE, "delivery.status."+stage.name().toLowerCase(), event);
    }
    @Scheduled(fixedDelay=1000) @Transactional
    public void tick() {
        for(var candidate:jobs.findTop20ByFinishedFalseAndNextStageAtLessThanEqualOrderByNextStageAtAsc(Instant.now())) {
            var job=jobs.lock(candidate.getOrderId()).orElseThrow();
            if(job.isFinished() || job.getNextStageAt().isAfter(Instant.now())) continue;
            var stage=DeliveryStatusEvent.Stage.values()[job.getNextStage()];
            UUID id=UUID.nameUUIDFromBytes(("delivery:"+job.getOrderId()+":"+stage).getBytes(StandardCharsets.UTF_8));
            var event=new DeliveryStatusEvent(id,job.getOrderId(),stage,job.getNextStage()==job.getLostStage(),job.getNextStageAt());
            try {
                var confirmation=new CorrelationData(id.toString());
                rabbit.convertAndSend(RabbitConstants.STORE_EVENTS_EXCHANGE,"delivery.status."+stage.name().toLowerCase(),event,confirmation);
                if(!confirmation.getFuture().get(3,TimeUnit.SECONDS).isAck() || confirmation.getReturned()!=null)
                    throw new IllegalStateException("Delivery event not confirmed/routed");
                job.advance(stageDelay);
                log.info("DELIVERY stage confirmed order={} stage={} lost={} messageId={}",job.getOrderId(),stage,event.lost(),id);
            } catch(Exception ex) { log.warn("Delivery progress retained order={} error={}",job.getOrderId(),ex.toString()); break; }
        }
    }
}
