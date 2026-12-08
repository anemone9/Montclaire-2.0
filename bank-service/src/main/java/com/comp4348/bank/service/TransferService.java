package com.comp4348.bank.service;

import com.comp4348.bank.domain.*;
import com.comp4348.bank.repository.*;
import com.comp4348.common.events.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.*;
import java.util.*;

@Service
public class TransferService {
    private static final Logger log = LoggerFactory.getLogger(TransferService.class);
    private final AccountRepository accounts;
    private final TransferReceiptRepository receipts;
    public TransferService(AccountRepository accounts, TransferReceiptRepository receipts) {
        this.accounts = accounts; this.receipts = receipts;
    }
    @Transactional
    public PaymentResponse transfer(String key, PaymentRequest request) {
        if (request == null || request.orderId() == null || request.orderId() <= 0 || request.amount() == null
                || request.amount().signum() <= 0 || request.amount().stripTrailingZeros().scale() > 2
                || request.amount().precision() - request.amount().scale() > 10
                || request.customerAccountId() == null || request.customerAccountId().isBlank()
                || request.storeAccountId() == null || request.storeAccountId().isBlank()
                || request.customerAccountId().equals(request.storeAccountId()) || key == null || key.isBlank() || key.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid transfer or idempotency key");
        }
        // Both accounts locked in stable order: concurrent payments/refunds cannot lose balance updates.
        List<String> ids = new ArrayList<>(List.of(request.customerAccountId(), request.storeAccountId()));
        Collections.sort(ids);
        Map<String, Account> locked = new HashMap<>();
        for (String id : ids) accounts.lock(id).ifPresent(a -> locked.put(id, a));
        TransferReceipt prior = receipts.findById(key).orElse(null);
        if (prior != null) {
            if (!prior.matches(request)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency key reused with different transfer");
            log.info("BANK replay key={} order={} reference={}", key, request.orderId(), prior.getReference());
            return prior.response();
        }
        Account source = locked.get(request.customerAccountId()), target = locked.get(request.storeAccountId());
        String failure = source == null || target == null ? "unknown account"
                : source.getBalance().compareTo(request.amount()) < 0 ? "insufficient funds" : null;
        String reference = null;
        if (failure == null) {
            source.setBalance(source.getBalance().subtract(request.amount()));
            target.setBalance(target.getBalance().add(request.amount()));
            reference = UUID.randomUUID().toString();
        }
        TransferReceipt receipt = receipts.save(new TransferReceipt(key, request, failure == null, reference, failure));
        log.info("BANK committed key={} order={} success={} reference={}", key, request.orderId(), failure == null, reference);
        return receipt.response();
    }
}
