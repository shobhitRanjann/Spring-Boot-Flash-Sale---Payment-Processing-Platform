package com.flashsale.product;

import com.flashsale.common.dto.InventoryRequest;
import com.flashsale.product.dto.CreateProductRequest;
import com.flashsale.product.dto.ProductResponse;
import com.flashsale.product.entity.Product;
import com.flashsale.product.exception.InsufficientInventoryException;
import com.flashsale.product.exception.ProductNotFoundException;
import com.flashsale.product.exception.SaleNotActiveException;
import com.flashsale.product.lock.DistributedLockService;
import com.flashsale.product.repository.ProductRepository;
import com.flashsale.product.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock private ProductRepository productRepository;
    @Mock private DistributedLockService lockService;

    @InjectMocks
    private ProductService productService;

    private Product activeProduct;

    @BeforeEach
    void setUp() {
        activeProduct = Product.builder()
            .id(1L).name("iPhone 17").price(100000L)
            .stock(10).reservedStock(0)
            .saleStartTime(LocalDateTime.now().minusHours(1))
            .saleEndTime(LocalDateTime.now().plusHours(1))
            .build();

        lenient().when(lockService.executeWithLock(anyString(), any())).thenAnswer(inv -> {
            Supplier<?> supplier = inv.getArgument(1);
            return supplier.get();
        });
    }

    @Test
    void createProduct_savesAndReturnsResponse() {
        when(productRepository.save(any())).thenReturn(activeProduct);
        CreateProductRequest req = new CreateProductRequest();
        req.setName("iPhone 17"); req.setPrice(100000L); req.setStock(10);
        req.setSaleStartTime(activeProduct.getSaleStartTime());
        req.setSaleEndTime(activeProduct.getSaleEndTime());

        ProductResponse response = productService.createProduct(req);
        assertThat(response.getName()).isEqualTo("iPhone 17");
    }

    @Test
    void reserveInventory_throwsInsufficientInventory_whenNotEnoughStock() {
        activeProduct.setStock(1); activeProduct.setReservedStock(0);
        when(productRepository.findByIdWithLock(1L)).thenReturn(Optional.of(activeProduct));

        assertThatThrownBy(() -> productService.reserveInventory(1L, new InventoryRequest(2)))
            .isInstanceOf(InsufficientInventoryException.class);
    }

    @Test
    void reserveInventory_throwsSaleNotActive_whenOutsideWindow() {
        activeProduct.setSaleStartTime(LocalDateTime.now().plusHours(1));
        when(productRepository.findByIdWithLock(1L)).thenReturn(Optional.of(activeProduct));

        assertThatThrownBy(() -> productService.reserveInventory(1L, new InventoryRequest(1)))
            .isInstanceOf(SaleNotActiveException.class);
    }

    @Test
    void reserveInventory_updatesAvailableAndReservedStock() {
        when(productRepository.findByIdWithLock(1L)).thenReturn(Optional.of(activeProduct));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse response = productService.reserveInventory(1L, new InventoryRequest(3));

        assertThat(response.getStock()).isEqualTo(7);
        assertThat(response.getReservedStock()).isEqualTo(3);
    }

    @Test
    void releaseInventory_restoresAvailableStockAndDecreasesReserved() {
        activeProduct.setStock(7);
        activeProduct.setReservedStock(3);
        when(productRepository.findByIdWithLock(1L)).thenReturn(Optional.of(activeProduct));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse response = productService.releaseInventory(1L, new InventoryRequest(2));

        assertThat(response.getStock()).isEqualTo(9);
        assertThat(response.getReservedStock()).isEqualTo(1);
    }

    @Test
    void confirmInventory_clearsReservedWithoutChangingStock() {
        activeProduct.setStock(7);
        activeProduct.setReservedStock(3);
        when(productRepository.findByIdWithLock(1L)).thenReturn(Optional.of(activeProduct));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductResponse response = productService.confirmInventory(1L, new InventoryRequest(2));

        assertThat(response.getStock()).isEqualTo(7);
        assertThat(response.getReservedStock()).isEqualTo(1);
    }

    @Test
    void getProduct_throwsNotFound_whenMissing() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> productService.getProduct(99L))
            .isInstanceOf(ProductNotFoundException.class);
    }
}
