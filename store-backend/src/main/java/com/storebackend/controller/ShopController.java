package com.storebackend.controller;

import com.storebackend.config.DeliveryCountries;
import com.storebackend.service.ProductService;
import com.storebackend.models.Contact;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
public class ShopController {
    private final ProductService products;
    private final String currency;
    private final BigDecimal shipping;
    private final String pickup;
    private final DeliveryCountries destinations;

    public ShopController(ProductService products, @Value("${shop.currency}") String currency,
                          @Value("${orders.shipping-cost}") BigDecimal shipping,
                          @Value("${shop.pickup}") String pickup, DeliveryCountries destinations) {
        if (Currency.getInstance(currency).getDefaultFractionDigits() != 2 || pickup.isBlank()) {
            throw new IllegalArgumentException("Configure a two-decimal currency and a pickup location");
        }
        this.products = products;
        this.currency = currency;
        this.shipping = shipping;
        this.pickup = pickup;
        this.destinations = destinations;
    }

    public record Shop(String currency, BigDecimal shipping, String pickup, List<String> categories) {}

    @GetMapping("/api/v1/shop")
    public Shop shop() {
        return new Shop(currency, shipping, pickup, products.categories());
    }

    @GetMapping("/api/v1/shop/countries")
    public List<String> countries(@RequestParam(defaultValue = "false") boolean delivery) {
        return delivery ? destinations.names() : Contact.COUNTRIES;
    }
}
