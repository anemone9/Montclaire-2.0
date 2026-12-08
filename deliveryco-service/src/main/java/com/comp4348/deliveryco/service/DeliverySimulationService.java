package com.comp4348.deliveryco.service;
import com.comp4348.common.events.DeliveryRequestEvent;
import com.comp4348.deliveryco.domain.DeliveryJob;
import com.comp4348.deliveryco.repository.DeliveryJobRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.*;
import java.util.concurrent.ThreadLocalRandom;
@Service
public class DeliverySimulationService {
    private static final Logger log=LoggerFactory.getLogger(DeliverySimulationService.class);
    private final DeliveryJobRepository jobs;
    private final ObjectMapper mapper;
    private final double lossProbability;
    public DeliverySimulationService(DeliveryJobRepository jobs,ObjectMapper mapper,@Value("${simulation.loss-probability:0.05}") double probability) {
        if(probability<0 || probability>1) throw new IllegalArgumentException("Invalid loss probability");
        this.jobs=jobs; this.mapper=mapper; lossProbability=probability;
    }
    @Transactional
    public void accept(DeliveryRequestEvent request) {
        if(request.orderId()==null || request.orderId()<=0 || request.customerAddress()==null || request.customerAddress().isBlank()
                || request.warehouseItems()==null || request.warehouseItems().isEmpty()
                || request.warehouseItems().stream().anyMatch(w->w.warehouseId()==null || w.warehouseId()<=0 || w.items()==null || w.items().isEmpty()
                    || w.items().stream().anyMatch(i->i.productId()==null || i.productId()<=0 || i.quantity()<=0)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid delivery request");
        String json;
        try { json=mapper.writeValueAsString(request); } catch(Exception ex) { throw new IllegalArgumentException(ex); }
        DeliveryJob existing=jobs.lock(request.orderId()).orElse(null);
        if(existing!=null) {
            if(!existing.getRequestJson().equals(json)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Order already has a different delivery request");
            log.info("DELIVERY replay order={} nextStage={}; no second delivery created",request.orderId(),existing.getNextStage()); return;
        }
        int lostStage=-1;
        for(int i=0;i<4;i++) if(ThreadLocalRandom.current().nextDouble()<lossProbability) { lostStage=i; break; }
        jobs.saveAndFlush(new DeliveryJob(request.orderId(),json,lostStage));
        log.info("DELIVERY accepted order={} warehouses={}",request.orderId(),request.warehouseItems().size());
    }
}
