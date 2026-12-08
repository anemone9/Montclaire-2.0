package com.comp4348.store.paymentdispatch.client;
import com.comp4348.common.events.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.slf4j.*;
@Component
public class BankClient {
    private static final Logger log=LoggerFactory.getLogger(BankClient.class);
    private final RestClient client;
    public BankClient(@Value("${services.bank.base-url}") String url) {
        var factory=new SimpleClientHttpRequestFactory(); factory.setConnectTimeout(2000); factory.setReadTimeout(2000);
        client=RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
    public PaymentResponse transfer(PaymentRequest request) { return transfer(request, "payment"); }
    public PaymentResponse transfer(PaymentRequest request, String operation) {
        String key="order:"+request.orderId()+":"+operation;
        log.info("OUT Bank transfer order={} key={} amount={}",request.orderId(),key,request.amount());
        PaymentResponse response=client.post().uri("/transfer").header("Idempotency-Key",key).body(request)
                .retrieve().body(PaymentResponse.class);
        if(response==null || !request.orderId().equals(response.orderId())
                || response.success() && (response.reference()==null || response.reference().isBlank())) {
            throw new IllegalStateException("Invalid Bank response; outcome must be reconciled by retrying same key");
        }
        return response;
    }
}
