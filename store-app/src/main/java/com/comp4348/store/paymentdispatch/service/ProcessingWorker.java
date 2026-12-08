package com.comp4348.store.paymentdispatch.service;
import com.comp4348.store.paymentdispatch.repository.ProcessingTaskRepository;
import com.comp4348.store.paymentdispatch.domain.ProcessingTask.Phase;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.slf4j.*;
import java.time.Instant;
@Component @ConditionalOnProperty(name="store.processing.enabled",havingValue="true")
public class ProcessingWorker {
    private static final Logger log=LoggerFactory.getLogger(ProcessingWorker.class);
    private final TaskCoordinator coordinator;
    private final ProcessingTaskRepository tasks;
    private final PaymentService payment;
    private final DispatchService dispatch;
    public ProcessingWorker(TaskCoordinator coordinator,ProcessingTaskRepository tasks,PaymentService payment,DispatchService dispatch) {
        this.coordinator=coordinator; this.tasks=tasks; this.payment=payment; this.dispatch=dispatch;
    }
    @Scheduled(fixedDelayString="${store.processing.poll-ms:1000}")
    public void tick() {
        coordinator.discover();
        for(Long id:tasks.due(Instant.now(),PageRequest.of(0,20))) {
            try { processOne(id); } catch(Exception ex) { log.error("Worker failed order={}; durable task retained",id,ex); }
        }
    }
    public void processOne(Long id) {
        var claim=coordinator.claim(id);
        if(claim==null) return;
        try { if(claim.phase()==Phase.DISPATCH) dispatch.process(claim); else payment.process(claim); }
        catch(Exception ex) { coordinator.failed(claim,ex); }
    }
}
