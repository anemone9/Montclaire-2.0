package com.comp4348.store.orderinitiation.service;

import com.comp4348.store.common.exception.ResourceNotFoundException;
import com.comp4348.store.orderinitiation.repository.ProductRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import java.math.BigDecimal;

@Service
public class ProductPriceService {
    private record PriceChanged(long id) {}
    private final ProductRepository products;
    private final ApplicationEventPublisher events;
    private final ProductMetadataCache cache;

    public ProductPriceService(ProductRepository products, ApplicationEventPublisher events, ProductMetadataCache cache) {
        this.products = products;
        this.events = events;
        this.cache = cache;
    }

    @Transactional
    public void update(long id, BigDecimal price) {
        var product = products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        product.changePrice(price);
        events.publishEvent(new PriceChanged(id));
    }

    @TransactionalEventListener
    public void afterCommit(PriceChanged event) { cache.invalidate(event.id()); }
}
