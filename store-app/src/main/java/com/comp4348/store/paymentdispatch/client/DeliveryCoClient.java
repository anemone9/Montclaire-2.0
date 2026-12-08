package com.comp4348.store.paymentdispatch.client;
import com.comp4348.common.events.DeliveryRequestEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.slf4j.*;
@Component
public class DeliveryCoClient {
    private static final Logger log=LoggerFactory.getLogger(DeliveryCoClient.class);
    private final RestClient client;
    public DeliveryCoClient(@Value("${services.deliveryco.base-url}") String url) {
        var factory=new SimpleClientHttpRequestFactory(); factory.setConnectTimeout(2000); factory.setReadTimeout(2000);
        client=RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
    public void requestDelivery(DeliveryRequestEvent request) {
        log.info("OUT DeliveryCo order={} warehouses={}",request.orderId(),request.warehouseItems().size());
        client.post().uri("/deliveries").header("Idempotency-Key","order:"+request.orderId()+":delivery")
                .body(request).retrieve().toBodilessEntity();
    }
}
