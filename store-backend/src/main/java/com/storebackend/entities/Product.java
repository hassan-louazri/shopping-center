package com.storebackend.entities;

import com.storebackend.models.ProductDTO;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Document(collection = "products")
public class Product {
    @Id private String id;
    @Indexed(unique = true) private String name;
    @Field(targetType = FieldType.DECIMAL128) private BigDecimal price;
    private String image;
    private Integer quantity;
    private String category;
    private String description;
    private boolean featured;
    @Version private Long version;

    public Product(String name, BigDecimal price, String image, Integer quantity) {
        this.name = name;
        this.price = price;
        this.image = image;
        this.quantity = quantity;
    }

    public Product(String id, String name, BigDecimal price, String image, Integer quantity) {
        this(name, price, image, quantity);
        this.id = id;
    }

    public Product(ProductDTO input) {
        this(input.getName(), input.getPrice(), input.getImage(), input.getQuantity());
        category = input.getCategory();
        description = input.getDescription();
        featured = input.isFeatured();
    }
}
