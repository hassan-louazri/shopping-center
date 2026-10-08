package com.storebackend.entities;

import java.util.Map;
import java.math.BigDecimal;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;


@Document(collection = "orders")
public class Order {

    @Id
    private String id;
    
    private String user;
    private Map<String, Integer> products;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal subtotal;
    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal shippingCost;
    public enum Status { PLACED, CANCELLED }
    // Missing status identifies legacy orders whose inventory was never reserved.
    private Status status;
    @Version
    private Long version;
    
    public Order() {}
    
    public Order(String user, Map<String, Integer> products, BigDecimal subtotal, BigDecimal shippingCost) {
        this.user = user;
        this.products = Map.copyOf(products);
        this.subtotal = subtotal;
        this.shippingCost = shippingCost;
        this.status = Status.PLACED;
    }
    
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public void setId(String id) { this.id = id; }
    public BigDecimal getTotal() {
        return subtotal == null || shippingCost == null ? null : subtotal.add(shippingCost);
    }

    public String getId() {
        return this.id;
    }

    public String getUser() {
        return user;
    }

    public void setUser(String userId) {
        this.user = userId;
    } 

    public Map<String, Integer> getProducts() {
        return products;
    }

    public void setProducts(Map<String, Integer> products) {
        this.products = Map.copyOf(products);
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = subtotal;
    }
    
    public BigDecimal getShippingCost() {
        return shippingCost;
    }

    public void setShippingCost(BigDecimal shippingCost) {
        this.shippingCost = shippingCost;
    }
    
}
