package com.storebackend.models;

import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

@Data
@NoArgsConstructor
public class ProductDTO {
    private String name;
    private BigDecimal price;
    private String image;
    private Integer quantity;
    private Long version;
    private String category;
    private String description;
    private boolean featured;

    public ProductDTO(String name, BigDecimal price, String image, Integer quantity) {
        this.name = name;
        this.price = price;
        this.image = image;
        this.quantity = quantity;
    }
}
