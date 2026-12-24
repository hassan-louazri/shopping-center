package com.storebackend.service;

import com.storebackend.entities.Order;
import com.storebackend.entities.Product;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.models.ProductDTO;
import com.storebackend.repository.ProductRepository;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.RoundingMode;
import org.bson.types.Decimal128;
import java.util.List;

@Service
public class ProductService {
    private final ProductRepository products;
    private final MongoTemplate mongo;

    public ProductService(ProductRepository products, MongoTemplate mongo) {
        this.products = products;
        this.mongo = mongo;
    }

    public List<Product> getProducts() { return products.findAll(); }

    public Product getProduct(String id) {
        requireId(id);
        return products.findById(id).orElse(null);
    }

    public Product addProduct(ProductDTO input) {
        validate(input);
        if (products.findByName(input.getName()).isPresent()) {
            throw new BadRequestException("Invalid Request. Product already exists.");
        }
        return products.save(new Product(input));
    }

    @Transactional
    public Boolean updateProduct(String id, ProductDTO input) {
        requireId(id);
        validate(input);
        if (!products.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found");
        var result = mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("version").is(input.getVersion())),
                new Update().set("name", input.getName()).set("price", input.getPrice())
                        .set("image", input.getImage()).set("quantity", input.getQuantity()).inc("version", 1),
                Product.class);
        if (result.getModifiedCount() != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product changed; refresh its version");
        }
        return true;
    }

    @Transactional
    public Boolean deleteProduct(String id) {
        requireId(id);
        Product product = products.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (mongo.exists(Query.query(Criteria.where("status").is(Order.Status.PLACED)
                .and("products." + id).exists(true)), Order.class)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product is reserved by an active order");
        }
        var result = mongo.remove(Query.query(Criteria.where("_id").is(id).and("version").is(product.getVersion())),
                Product.class);
        if (result.getDeletedCount() != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product changed; retry deletion");
        }
        return true;
    }

    private void requireId(String id) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Product ID cannot be null or empty");
        if (id.contains(".") || id.startsWith("$")) throw new BadRequestException("Invalid product ID");
    }

    private void validate(ProductDTO input) {
        if (input == null || input.getName() == null || input.getName().isBlank()
                || input.getPrice() == null || input.getPrice().signum() <= 0
                || input.getQuantity() == null || input.getQuantity() < 0
                || input.getVersion() != null && input.getVersion() < 0) {
            throw new BadRequestException("Invalid Request. Please check price and/or quantity values.");
        }
        try {
            input.setPrice(input.getPrice().setScale(2, RoundingMode.UNNECESSARY));
            new Decimal128(input.getPrice());
        } catch (ArithmeticException | NumberFormatException e) {
            throw new BadRequestException("Product prices must use supported two-decimal precision");
        }
    }
}
