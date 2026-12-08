package com.comp4348.bank.controller;

import com.comp4348.bank.repository.*;
import com.comp4348.bank.domain.*;
import com.comp4348.bank.service.TransferService;
import com.comp4348.common.events.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** Local mock controls are for assignment demonstrations, not production administration. */
@RestController
public class BankController {
    private final TransferService transfers;
    private final AccountRepository accounts;
    private final TransferReceiptRepository receipts;
    private final FaultSwitch faults = new FaultSwitch();
    public BankController(TransferService transfers, AccountRepository accounts, TransferReceiptRepository receipts) {
        this.transfers = transfers; this.accounts = accounts; this.receipts = receipts;
    }
    @PostMapping("/transfer")
    public PaymentResponse transfer(@RequestHeader(value="Idempotency-Key", required=false) String key,
                                    @RequestBody PaymentRequest request) {
        faults.beforeRequest();
        if (key == null) key = "order:" + request.orderId() + ":payment";
        PaymentResponse result = transfers.transfer(key, request); // transaction commits before simulated response loss
        faults.afterCommit();
        return result;
    }
    public record ModeRequest(FaultSwitch.Mode mode) { }
    @PostMapping("/simulation/mode") public FaultSwitch.Mode mode(@RequestBody ModeRequest request) {
        if (request.mode() == null) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
        faults.set(request.mode()); return faults.get();
    }
    @GetMapping("/simulation/mode") public FaultSwitch.Mode mode() { return faults.get(); }
    @GetMapping("/simulation/accounts") public List<Account> accounts() { return accounts.findAll(); }
    @GetMapping("/simulation/transfers") public List<TransferReceipt> receipts() { return receipts.findAll(); }
}
