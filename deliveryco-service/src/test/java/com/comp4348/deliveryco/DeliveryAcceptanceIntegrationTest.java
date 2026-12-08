package com.comp4348.deliveryco;
import com.comp4348.common.events.DeliveryRequestEvent;
import com.comp4348.deliveryco.controller.*;
import com.comp4348.deliveryco.repository.DeliveryJobRepository;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.*;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:delivery-test;DB_CLOSE_DELAY=-1","spring.jpa.hibernate.ddl-auto=create-drop",
        "simulation.progress-enabled=false","spring.rabbitmq.dynamic=false","simulation.loss-probability=0"})
class DeliveryAcceptanceIntegrationTest {
    @Autowired DeliveryController controller;
    @Autowired DeliveryJobRepository jobs;
    DeliveryRequestEvent request=new DeliveryRequestEvent(42L,"Sydney",List.of(
        new DeliveryRequestEvent.WarehouseItems(1L,List.of(new DeliveryRequestEvent.OrderLine(3L,10))),
        new DeliveryRequestEvent.WarehouseItems(2L,List.of(new DeliveryRequestEvent.OrderLine(3L,5)))));
    @BeforeEach void seed() { jobs.deleteAll(); controller.mode(new DeliveryController.ModeRequest(FaultSwitch.Mode.NORMAL)); }
    @Test void lostResponseAndRetryCreateOnePersistentDelivery() {
        controller.mode(new DeliveryController.ModeRequest(FaultSwitch.Mode.LOSE_RESPONSE_ONCE));
        assertEquals(504,assertThrows(ResponseStatusException.class,()->controller.requestDelivery(request)).getStatusCode().value());
        controller.requestDelivery(request); controller.requestDelivery(request);
        assertEquals(1,jobs.count()); assertEquals(0,jobs.findById(42L).orElseThrow().getNextStage());
    }
    @Test void outageLeavesNoDeliveryThenRecovers() {
        controller.mode(new DeliveryController.ModeRequest(FaultSwitch.Mode.UNAVAILABLE));
        assertThrows(ResponseStatusException.class,()->controller.requestDelivery(request)); assertEquals(0,jobs.count());
        controller.mode(new DeliveryController.ModeRequest(FaultSwitch.Mode.NORMAL)); controller.requestDelivery(request); assertEquals(1,jobs.count());
    }
    @Test void alteredDuplicateIsRejected() {
        controller.requestDelivery(request);
        assertEquals(409,assertThrows(ResponseStatusException.class,()->controller.requestDelivery(new DeliveryRequestEvent(42L,"Changed",request.warehouseItems()))).getStatusCode().value());
    }
    @Test void concurrentDuplicateAcceptanceCreatesOneDelivery() throws Exception {
        System.out.println("TEST: 2 threads submit the SAME delivery request at once -- must create exactly one delivery job.");
        var pool=Executors.newFixedThreadPool(2);
        long[] startedAt=new long[2]; long[] finishedAt=new long[2];
        try {
            var results=pool.invokeAll(List.<Callable<Object>>of(
                    ()->{ startedAt[0]=System.nanoTime(); try { return controller.requestDelivery(request); } finally { finishedAt[0]=System.nanoTime(); } },
                    ()->{ startedAt[1]=System.nanoTime(); try { return controller.requestDelivery(request); } finally { finishedAt[1]=System.nanoTime(); } }));
            for(var result:results) assertEquals(202,((org.springframework.http.ResponseEntity<?>)result.get()).getStatusCode().value());
            assertEquals(1,jobs.count());
            System.out.printf("RACE TIMING: gap between the two threads' starts=%.3fms -- threadA took %.3fms, threadB took %.3fms%n",
                    Math.abs(startedAt[1]-startedAt[0])/1_000_000.0, (finishedAt[0]-startedAt[0])/1_000_000.0, (finishedAt[1]-startedAt[1])/1_000_000.0);
            System.out.println("RACE EVIDENCE concurrentDuplicateAcceptanceCreatesOneDelivery: deliveryJobsCreated="+jobs.count());
        } finally { pool.shutdownNow(); }
    }
    @Test void lossStopsLaterStages() {
        var job=new com.comp4348.deliveryco.domain.DeliveryJob(42L,"{}",1);
        job.advance(5); assertFalse(job.isFinished()); job.advance(5); assertTrue(job.isFinished()); assertEquals(1,job.getNextStage());
    }
}
