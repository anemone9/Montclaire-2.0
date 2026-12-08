package com.comp4348.store.orderinitiation.service;

import com.comp4348.store.common.exception.ResourceNotFoundException;
import com.comp4348.store.orderinitiation.repository.WarehouseStockRepository;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;

@Service
public class ProductCatalogService {
    private final ProductMetadataCache metadata;
    private final WarehouseStockRepository stocks;

    public ProductCatalogService(ProductMetadataCache metadata, WarehouseStockRepository stocks) {
        this.metadata = metadata;
        this.stocks = stocks;
    }

    public record ProductResponse(Long id, String name, BigDecimal price, long availableQuantity) { }

    public List<ProductResponse> browse() {
        var products = metadata.list();
        var quantities = new HashMap<Long, Long>();
        for (var row : stocks.availableByProduct()) quantities.put(row.getProductId(), row.getAvailable());
        return products.stream().map(p -> response(p, quantities.getOrDefault(p.id(), 0L))).toList();
    }

    public ProductResponse find(Long id) {
        if (id <= 0) throw missing();
        var product = metadata.detail(id).orElseThrow(this::missing);
        return response(product, stocks.availableFor(id));
    }

    private ResourceNotFoundException missing() { return new ResourceNotFoundException("Product not found"); }

    private ProductResponse response(ProductMetadataCache.Info p, long stock) {
        return new ProductResponse(p.id(), p.name(), p.price(), stock);
    }
}
