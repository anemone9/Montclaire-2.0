package com.comp4348.emailservice.listener;

import com.comp4348.common.events.EmailNotificationEvent;
import com.comp4348.common.messaging.RabbitConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

// Owner: Member C.
// Spec Assumptions: "EmailService prints a log message indicating that a
// message was sent to a certain email for this assignment; it does not
// send an actual email."
@Component
public class EmailNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationListener.class);

    @RabbitListener(queues = RabbitConstants.EMAIL_NOTIFICATION_QUEUE)
    public void onEmailNotification(EmailNotificationEvent event) {
        log.info("Email sent to {} | subject=\"{}\" | body=\"{}\"",
                event.toEmail(), event.subject(), event.body());
    }
}
