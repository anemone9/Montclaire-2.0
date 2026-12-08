package com.comp4348.deliveryco.controller;
import com.comp4348.common.events.DeliveryRequestEvent;
import com.comp4348.common.events.DeliveryStatusEvent;
import com.comp4348.deliveryco.service.DeliverySimulationService;
import com.comp4348.deliveryco.service.DeliveryProgressService;
import com.comp4348.deliveryco.repository.DeliveryJobRepository;
import com.comp4348.deliveryco.domain.DeliveryJob;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.ObjectProvider;
import java.util.List;
@RestController
public class DeliveryController {
    private final DeliverySimulationService simulation;
    private final ObjectProvider<DeliveryProgressService> progress;
    private final DeliveryJobRepository jobs;
    private final FaultSwitch faults=new FaultSwitch();
    public DeliveryController(DeliverySimulationService simulation,ObjectProvider<DeliveryProgressService> progress,DeliveryJobRepository jobs) {
        this.simulation=simulation; this.progress=progress; this.jobs=jobs;
    }
    @PostMapping("/deliveries")
    public ResponseEntity<Void> requestDelivery(@RequestBody DeliveryRequestEvent request) {
        faults.beforeRequest();
        try { simulation.accept(request); }
        catch(DataIntegrityViolationException concurrentDuplicate) { simulation.accept(request); }
        faults.afterCommit();
        return ResponseEntity.accepted().build();
    }
    /** Demo-only: re-sends a stage event with the same deterministic messageId as before, to show duplicate-message handling. */
    @PostMapping("/admin/deliveries/{orderId}/replay")
    public ResponseEntity<Void> replay(@PathVariable Long orderId, @RequestParam DeliveryStatusEvent.Stage stage) {
        var progressService=progress.getIfAvailable();
        if(progressService==null) throw new org.springframework.web.server.ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,"Delivery progress simulation is disabled");
        progressService.replay(orderId, stage);
        return ResponseEntity.accepted().build();
    }

    public record ModeRequest(FaultSwitch.Mode mode) { }
    @PostMapping("/simulation/mode") public FaultSwitch.Mode mode(@RequestBody ModeRequest request) {
        if(request.mode()==null) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST);
        faults.set(request.mode()); return faults.get();
    }
    @GetMapping("/simulation/mode") public FaultSwitch.Mode mode() { return faults.get(); }
    @GetMapping("/simulation/deliveries") public List<DeliveryJob> jobs() { return jobs.findAll(); }
}
