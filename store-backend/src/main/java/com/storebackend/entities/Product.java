package com.storebackend.entities;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;
import java.math.BigDecimal;

import com.storebackend.models.ProductDTO;

import lombok.NoArgsConstructor;

@NoArgsConstructor
@Document(collection = "products") 
public class Product {

    @Id
    private String id;
    
    private String name;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal price;
    private String image;
    private Integer quantity;
    @Version
    private Long version;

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

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }

    public Product(ProductDTO productDTO) {
        this.name = productDTO.getName();
        this.price = productDTO.getPrice();
        this.image = productDTO.getImage();
        this.quantity = productDTO.getQuantity();
    }
    
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }
    
    public BigDecimal getPrice() {
        return this.price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }
    
    public String getImage() {
        return this.image;
    }
    
    public void setImage(String imgLink) {
        this.image = imgLink;
    }
    
    public Integer getQuantity() {
        return quantity;
    }
    
    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
}
