package com.flashsale.product.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class CreateProductRequest {
    private String name;
    private Long price;
    private Integer stock;
    private LocalDateTime saleStartTime;
    private LocalDateTime saleEndTime;
}
