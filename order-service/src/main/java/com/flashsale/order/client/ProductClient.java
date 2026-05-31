package com.flashsale.order.client;

import com.flashsale.common.dto.InventoryRequest;
import com.flashsale.order.dto.ProductDto;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
@RequiredArgsConstructor
public class ProductClient {

    private final RestTemplate restTemplate;

    @Value("${services.product.base-url}")
    private String productServiceBaseUrl;

    public ProductDto getProduct(Long productId) {
        return restTemplate.getForObject(
            productServiceBaseUrl + "/api/products/" + productId,
            ProductDto.class
        );
    }

    public void reserveInventory(Long productId, Integer quantity) {
        restTemplate.postForObject(
            productServiceBaseUrl + "/api/products/" + productId + "/reserve",
            new InventoryRequest(quantity),
            Void.class
        );
    }

    public void releaseInventory(Long productId, Integer quantity) {
        restTemplate.postForObject(
            productServiceBaseUrl + "/api/products/" + productId + "/release",
            new InventoryRequest(quantity),
            Void.class
        );
    }

    public void confirmInventory(Long productId, Integer quantity) {
        restTemplate.postForObject(
            productServiceBaseUrl + "/api/products/" + productId + "/confirm",
            new InventoryRequest(quantity),
            Void.class
        );
    }
}
