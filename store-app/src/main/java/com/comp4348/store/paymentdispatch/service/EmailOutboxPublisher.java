package com.comp4348.store.paymentdispatch.service;
import com.comp4348.common.events.EmailNotificationEvent;
import com.comp4348.common.messaging.RabbitConstants;
import com.comp4348.store.paymentdispatch.repository.EmailOutboxRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.slf4j.*;
import java.util.concurrent.TimeUnit;
@Component @ConditionalOnProperty(name="store.processing.enabled",havingValue="true")
public class EmailOutboxPublisher {
    private static final Logger log=LoggerFactory.getLogger(EmailOutboxPublisher.class);
    private final EmailOutboxRepository outbox;
    private final RabbitTemplate rabbit;
    public EmailOutboxPublisher(EmailOutboxRepository outbox,RabbitTemplate rabbit) { this.outbox=outbox; this.rabbit=rabbit; }
    @Scheduled(fixedDelayString="${store.processing.poll-ms:1000}")
    public void publish() {
        for(var email:outbox.findTop20ByPublishedFalseOrderByEventKeyAsc()) {
            try {
                CorrelationData confirmation=new CorrelationData(email.getEventKey());
                rabbit.convertAndSend(RabbitConstants.STORE_EVENTS_EXCHANGE,RabbitConstants.EMAIL_NOTIFICATION_ROUTING_KEY,
                        new EmailNotificationEvent(email.getToEmail(),email.getSubject(),email.getBody()),
                        message->{message.getMessageProperties().setMessageId(email.getEventKey()); return message;},confirmation);
                if(!confirmation.getFuture().get(3,TimeUnit.SECONDS).isAck() || confirmation.getReturned()!=null) throw new IllegalStateException("Email publish not confirmed/routed");
                email.markPublished(); outbox.save(email);
                log.info("OUT EmailService confirmed event={}",email.getEventKey());
            } catch(Exception ex) { log.warn("Email outbox retained event={} error={}",email.getEventKey(),ex.toString()); break; }
        }
    }
}
