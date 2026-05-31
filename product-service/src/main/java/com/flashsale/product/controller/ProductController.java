package com.flashsale.product.controller;

import com.flashsale.common.dto.InventoryRequest;
import com.flashsale.product.dto.CreateProductRequest;
import com.flashsale.product.dto.ProductResponse;
import com.flashsale.product.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Tag(name = "Products", description = "Product and inventory management")
public class ProductController {

    private final ProductService productService;

    @PostMapping
    @Operation(summary = "Create a new product")
    public ResponseEntity<ProductResponse> create(@RequestBody CreateProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(request));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get product by ID")
    public ResponseEntity<ProductResponse> get(@PathVariable("id") Long id) {
        return ResponseEntity.ok(productService.getProduct(id));
    }

    @PostMapping("/{id}/reserve")
    @Operation(summary = "Reserve inventory (internal)")
    public ResponseEntity<ProductResponse> reserve(@PathVariable("id") Long id, @RequestBody InventoryRequest request) {
        return ResponseEntity.ok(productService.reserveInventory(id, request));
    }

    @PostMapping("/{id}/release")
    @Operation(summary = "Release reserved inventory (internal)")
    public ResponseEntity<ProductResponse> release(@PathVariable("id") Long id, @RequestBody InventoryRequest request) {
        return ResponseEntity.ok(productService.releaseInventory(id, request));
    }

    @PostMapping("/{id}/confirm")
    @Operation(summary = "Confirm inventory deduction (internal)")
    public ResponseEntity<ProductResponse> confirm(@PathVariable("id") Long id, @RequestBody InventoryRequest request) {
        return ResponseEntity.ok(productService.confirmInventory(id, request));
    }
}
