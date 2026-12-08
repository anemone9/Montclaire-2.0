package com.comp4348.store.paymentdispatch.service;
import com.comp4348.store.paymentdispatch.client.BankClient;
import org.springframework.stereotype.Service;
@Service
public class PaymentService {
    private final BankClient bank;
    private final TaskCoordinator coordinator;
    public PaymentService(BankClient bank,TaskCoordinator coordinator) { this.bank=bank; this.coordinator=coordinator; }
    public void process(TaskCoordinator.Claim claim) {
        coordinator.transferred(claim,bank.transfer(claim.transfer(),claim.phase()==com.comp4348.store.paymentdispatch.domain.ProcessingTask.Phase.REFUND?"refund":"payment"));
    }
}
