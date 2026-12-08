package com.comp4348.bank;
import com.comp4348.bank.controller.*;
import com.comp4348.bank.repository.*;
import com.comp4348.bank.domain.Account;
import com.comp4348.bank.service.TransferService;
import com.comp4348.common.events.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:bank-test;DB_CLOSE_DELAY=-1","spring.jpa.hibernate.ddl-auto=create-drop"})
class BankTransferIntegrationTest {
    @Autowired BankController controller;
    @Autowired TransferService service;
    @Autowired AccountRepository accounts;
    @Autowired TransferReceiptRepository receipts;
    PaymentRequest request=new PaymentRequest(42L,"customer-1","store",new BigDecimal("100.00"));
    @BeforeEach void seed() {
        controller.mode(new BankController.ModeRequest(FaultSwitch.Mode.NORMAL));
        receipts.deleteAll(); accounts.deleteAll();
        accounts.save(new Account("customer-1",new BigDecimal("1000.00")));
        accounts.save(new Account("store",BigDecimal.ZERO));
    }
    @Test void lostResponseAfterCommitThenReplayDebitsOnce() {
        controller.mode(new BankController.ModeRequest(FaultSwitch.Mode.LOSE_RESPONSE_ONCE));
        assertEquals(504,assertThrows(ResponseStatusException.class,()->controller.transfer("order:42:payment",request)).getStatusCode().value());
        PaymentResponse replay=controller.transfer("order:42:payment",request);
        assertTrue(replay.success()); assertEquals(1,receipts.count());
        assertEquals(0,new BigDecimal("900").compareTo(accounts.findById("customer-1").orElseThrow().getBalance()));
        assertEquals(replay.reference(),service.transfer("order:42:payment",request).reference());
    }
    @Test void unavailableServiceHasNoFinancialSideEffectAndRecovers() {
        controller.mode(new BankController.ModeRequest(FaultSwitch.Mode.UNAVAILABLE));
        assertEquals(503,assertThrows(ResponseStatusException.class,()->controller.transfer("key",request)).getStatusCode().value());
        assertEquals(0,receipts.count());
        controller.mode(new BankController.ModeRequest(FaultSwitch.Mode.NORMAL));
        assertTrue(controller.transfer("key",request).success());
    }
    @Test void concurrentDuplicatesShareOneReferenceAndDebitOnce() throws Exception {
        System.out.println("TEST: 2 threads submit the SAME payment key at once -- must debit exactly once, both get the same reference.");
        var pool=Executors.newFixedThreadPool(2);
        long[] startedAt=new long[2]; long[] finishedAt=new long[2];
        try {
            var results=pool.invokeAll(List.<Callable<PaymentResponse>>of(
                    ()->{ startedAt[0]=System.nanoTime(); try { return service.transfer("key",request); } finally { finishedAt[0]=System.nanoTime(); } },
                    ()->{ startedAt[1]=System.nanoTime(); try { return service.transfer("key",request); } finally { finishedAt[1]=System.nanoTime(); } }));
            assertEquals(results.get(0).get().reference(),results.get(1).get().reference());
            assertEquals(1,receipts.count());
            assertEquals(0,new BigDecimal("900").compareTo(accounts.findById("customer-1").orElseThrow().getBalance()));
            System.out.printf("RACE TIMING: gap between the two threads' starts=%.3fms -- threadA took %.3fms, threadB took %.3fms%n",
                    Math.abs(startedAt[1]-startedAt[0])/1_000_000.0, (finishedAt[0]-startedAt[0])/1_000_000.0, (finishedAt[1]-startedAt[1])/1_000_000.0);
            System.out.println("RACE EVIDENCE concurrentDuplicatesShareOneReferenceAndDebitOnce: ref1="+results.get(0).get().reference()
                    +" ref2="+results.get(1).get().reference()+" receipts="+receipts.count()
                    +" balance="+accounts.findById("customer-1").orElseThrow().getBalance());
        } finally { pool.shutdownNow(); }
    }
    @Test void conflictingReplayIsRejectedAndRefundHasSeparateKey() {
        service.transfer("payment",request);
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.transfer("payment",new PaymentRequest(42L,"customer-1","store",new BigDecimal("101")))).getStatusCode().value());
        PaymentRequest refund=new PaymentRequest(42L,"store","customer-1",new BigDecimal("100"));
        assertTrue(service.transfer("refund",refund).success()); assertTrue(service.transfer("refund",refund).success());
        assertEquals(2,receipts.count());
        assertEquals(0,new BigDecimal("1000").compareTo(accounts.findById("customer-1").orElseThrow().getBalance()));
    }
    @Test void invalidAndRejectedPaymentsDoNotMoveFunds() {
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.transfer("invalid",new PaymentRequest(1L,"customer-1","store",new BigDecimal("-1")))).getStatusCode().value());
        var denied=service.transfer("denied",new PaymentRequest(2L,"customer-1","store",new BigDecimal("2000")));
        assertFalse(denied.success()); assertEquals("insufficient funds",denied.failureReason());
        assertEquals(0,new BigDecimal("1000").compareTo(accounts.findById("customer-1").orElseThrow().getBalance()));
    }
}
