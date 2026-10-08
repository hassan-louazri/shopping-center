package com.storebackend.models;
import java.util.Map;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class OrderDTO {
    private String user;
    private Map<String, Integer> products;
    private Long version;

    public OrderDTO(String user, Map<String, Integer> products) {
        this.user = user;
        this.products = products;
    }

    public String getUserId() {
        return this.user;
    }

    public Map<String, Integer> getProducts() {
        return this.products;
    }

}
