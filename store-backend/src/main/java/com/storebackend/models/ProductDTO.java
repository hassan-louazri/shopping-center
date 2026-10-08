package com.storebackend.models;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

@Data
@NoArgsConstructor

public class ProductDTO {
    @Getter
    private String name;
    @Getter
    private BigDecimal price;
    @Getter
    private String image;
    @Getter
    private Integer quantity;
    private Long version;

    public ProductDTO(String name, BigDecimal price, String image, Integer quantity) {
        this.name = name;
        this.price = price;
        this.image = image;
        this.quantity = quantity;
    }
}
