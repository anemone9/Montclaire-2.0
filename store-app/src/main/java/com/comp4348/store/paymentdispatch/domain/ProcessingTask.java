package com.comp4348.store.paymentdispatch.domain;
import jakarta.persistence.*;
import java.time.Instant;
@Entity @Table(name="processing_task")
public class ProcessingTask {
    public enum Phase { PAYMENT, DISPATCH, REFUND, DONE, BLOCKED }
    @Id private Long orderId;
    @Enumerated(EnumType.STRING) private Phase phase;
    private int attempts;
    private Instant nextAttemptAt;
    private Instant leaseUntil;
    private String leaseToken;
    @Column(length=1000) private String lastError;
    protected ProcessingTask() { }
    public ProcessingTask(Long orderId) { this.orderId=orderId; phase=Phase.PAYMENT; nextAttemptAt=Instant.now(); }
    public boolean available() { return phase!=Phase.DONE && phase!=Phase.BLOCKED && !nextAttemptAt.isAfter(Instant.now())
            && (leaseUntil==null || leaseUntil.isBefore(Instant.now())); }
    public String claim() { leaseToken=java.util.UUID.randomUUID().toString(); leaseUntil=Instant.now().plusSeconds(30); attempts++; return leaseToken; }
    public boolean owned(String token) { return token.equals(leaseToken); }
    public void advance(Phase phase, long delaySeconds) { this.phase=phase; nextAttemptAt=Instant.now().plusSeconds(delaySeconds); leaseUntil=null; leaseToken=null; lastError=null; }
    public void retry(String message) {
        lastError=message==null?"Unknown failure":message.substring(0, Math.min(1000,message.length()));
        nextAttemptAt=Instant.now().plusSeconds(Math.min(30, 1L << Math.min(attempts, 5))); leaseUntil=null; leaseToken=null;
    }
    public void block(String message) { retry(message); phase=Phase.BLOCKED; }
    public Long getOrderId() { return orderId; }
    public Phase getPhase() { return phase; }
    public int getAttempts() { return attempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getLeaseUntil() { return leaseUntil; }
    public String getLastError() { return lastError; }
}
