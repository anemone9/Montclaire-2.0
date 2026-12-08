package com.comp4348.store.orderinitiation.controller;

import com.comp4348.store.orderinitiation.service.ProductCatalogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Owner: Member A
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductCatalogService catalog;

    public ProductController(ProductCatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<ProductCatalogService.ProductResponse> browse() {
        return catalog.browse();
    }

    @GetMapping("/{id}")
    public ProductCatalogService.ProductResponse get(@PathVariable Long id) { return catalog.find(id); }
}
