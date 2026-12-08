package com.comp4348.bank.domain;

import com.comp4348.common.events.PaymentRequest;
import com.comp4348.common.events.PaymentResponse;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
public class TransferReceipt {
    @Id @Column(length = 100) private String requestKey;
    private Long orderId;
    private String sourceAccount;
    private String targetAccount;
    @Column(precision = 12, scale = 2) private BigDecimal amount;
    private boolean success;
    private String reference;
    private String failureReason;
    private Instant createdAt;
    protected TransferReceipt() { }
    public TransferReceipt(String key, PaymentRequest request, boolean success, String reference, String reason) {
        requestKey = key; orderId = request.orderId(); sourceAccount = request.customerAccountId();
        targetAccount = request.storeAccountId(); amount = request.amount(); this.success = success;
        this.reference = reference; failureReason = reason; createdAt = Instant.now();
    }
    public boolean matches(PaymentRequest r) {
        return orderId.equals(r.orderId()) && sourceAccount.equals(r.customerAccountId())
                && targetAccount.equals(r.storeAccountId()) && amount.compareTo(r.amount()) == 0;
    }
    public PaymentResponse response() { return new PaymentResponse(orderId, success, reference, failureReason); }
    public String getRequestKey() { return requestKey; }
    public Long getOrderId() { return orderId; }
    public BigDecimal getAmount() { return amount; }
    public boolean isSuccess() { return success; }
    public String getReference() { return reference; }
}
