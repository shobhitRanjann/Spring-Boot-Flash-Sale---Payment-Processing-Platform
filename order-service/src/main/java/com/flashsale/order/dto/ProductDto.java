package com.flashsale.order.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ProductDto {
    private Long id;
    private String name;
    private Long price;
    private Integer stock;
    private Integer reservedStock;
    private LocalDateTime saleStartTime;
    private LocalDateTime saleEndTime;
}
