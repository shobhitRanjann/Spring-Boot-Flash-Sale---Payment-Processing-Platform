package com.flashsale.product.dto;

import lombok.Builder;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Builder
public class ProductResponse {
    private Long id;
    private String name;
    private Long price;
    private Integer stock;
    private Integer reservedStock;
    private LocalDateTime saleStartTime;
    private LocalDateTime saleEndTime;
}
