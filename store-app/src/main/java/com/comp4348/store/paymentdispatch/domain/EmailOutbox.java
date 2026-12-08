package com.comp4348.store.paymentdispatch.domain;
import jakarta.persistence.*;
@Entity @Table(name="integration_email_outbox")
public class EmailOutbox {
    @Id @Column(length=100) private String eventKey;
    private Long orderId;
    private String toEmail;
    private String subject;
    @Column(columnDefinition="text") private String body;
    private boolean published;
    protected EmailOutbox() { }
    public EmailOutbox(Long orderId, String event, String email, String subject, String body) {
        this.orderId=orderId; eventKey="order:"+orderId+":"+event; toEmail=email; this.subject=subject; this.body=body;
    }
    public String getEventKey() { return eventKey; }
    public String getToEmail() { return toEmail; }
    public String getSubject() { return subject; }
    public String getBody() { return body; }
    public void markPublished() { published=true; }
}
