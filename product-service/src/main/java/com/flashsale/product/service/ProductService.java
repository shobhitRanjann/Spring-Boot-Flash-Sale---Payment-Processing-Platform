package com.flashsale.product.service;

import com.flashsale.common.dto.InventoryRequest;
import com.flashsale.product.dto.CreateProductRequest;
import com.flashsale.product.dto.ProductResponse;
import com.flashsale.product.entity.Product;
import com.flashsale.product.exception.InsufficientInventoryException;
import com.flashsale.product.exception.ProductNotFoundException;
import com.flashsale.product.exception.SaleNotActiveException;
import com.flashsale.product.lock.DistributedLockService;
import com.flashsale.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final DistributedLockService lockService;

    @Transactional
    public ProductResponse createProduct(CreateProductRequest request) {
        Product product = Product.builder()
            .name(request.getName())
            .price(request.getPrice())
            .stock(request.getStock())
            .reservedStock(0)
            .saleStartTime(request.getSaleStartTime())
            .saleEndTime(request.getSaleEndTime())
            .build();
        return toResponse(productRepository.save(product));
    }

    @Transactional(readOnly = true)
    public ProductResponse getProduct(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Transactional
    public ProductResponse reserveInventory(Long id, InventoryRequest request) {
        return lockService.executeWithLock(String.valueOf(id), () -> {
            Product product = productRepository.findByIdWithLock(id)
                .orElseThrow(() -> new ProductNotFoundException("Product not found: " + id));

            LocalDateTime now = LocalDateTime.now();
            if (now.isBefore(product.getSaleStartTime()) || now.isAfter(product.getSaleEndTime())) {
                throw new SaleNotActiveException("Sale is not currently active");
            }

            int available = product.getStock();
            if (available < request.getQuantity()) {
                throw new InsufficientInventoryException("Insufficient inventory");
            }

            product.setStock(product.getStock() - request.getQuantity());
            product.setReservedStock(product.getReservedStock() + request.getQuantity());
            return toResponse(productRepository.save(product));
        });
    }

    @Transactional
    public ProductResponse releaseInventory(Long id, InventoryRequest request) {
        return lockService.executeWithLock(String.valueOf(id), () -> {
            Product product = productRepository.findByIdWithLock(id)
                .orElseThrow(() -> new ProductNotFoundException("Product not found: " + id));
            int releasable = Math.min(product.getReservedStock(), request.getQuantity());
            product.setStock(product.getStock() + releasable);
            int newReserved = product.getReservedStock() - releasable;
            product.setReservedStock(newReserved);
            return toResponse(productRepository.save(product));
        });
    }

    @Transactional
    public ProductResponse confirmInventory(Long id, InventoryRequest request) {
        return lockService.executeWithLock(String.valueOf(id), () -> {
            Product product = productRepository.findByIdWithLock(id)
                .orElseThrow(() -> new ProductNotFoundException("Product not found: " + id));
            int confirmable = Math.min(product.getReservedStock(), request.getQuantity());
            product.setReservedStock(product.getReservedStock() - confirmable);
            return toResponse(productRepository.save(product));
        });
    }

    private Product findOrThrow(Long id) {
        return productRepository.findById(id)
            .orElseThrow(() -> new ProductNotFoundException("Product not found: " + id));
    }

    private ProductResponse toResponse(Product p) {
        return ProductResponse.builder()
            .id(p.getId())
            .name(p.getName())
            .price(p.getPrice())
            .stock(p.getStock())
            .reservedStock(p.getReservedStock())
            .saleStartTime(p.getSaleStartTime())
            .saleEndTime(p.getSaleEndTime())
            .build();
    }
}
