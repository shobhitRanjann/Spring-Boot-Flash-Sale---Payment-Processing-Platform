package com.flashsale.payment.client;

import com.flashsale.payment.dto.OrderDto;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
@RequiredArgsConstructor
public class OrderClient {

    private final RestTemplate restTemplate;

    @Value("${services.order.base-url}")
    private String orderServiceBaseUrl;

    public OrderDto getOrder(String orderId) {
        return restTemplate.getForObject(
            orderServiceBaseUrl + "/api/orders/" + orderId,
            OrderDto.class
        );
    }
}
