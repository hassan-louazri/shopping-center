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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.RoundingMode;
import org.bson.types.Decimal128;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.net.URI;

@Service
public class ProductService {
    private final ProductRepository products;
    private final MongoTemplate mongo;

    public ProductService(ProductRepository products, MongoTemplate mongo) {
        this.products = products;
        this.mongo = mongo;
    }

    public Page<Product> getProducts(String search, String category, String sort, boolean available, int page, int size) {
        if (page < 0 || page > 10000 || size < 1 || size > 100 || search.length() > 100 || category.length() > 50) {
            throw new BadRequestException("Invalid catalog filters");
        }
        Sort order = switch (sort) {
            case "featured" -> Sort.by(Sort.Direction.DESC, "featured");
            case "low" -> Sort.by("price");
            case "high" -> Sort.by(Sort.Direction.DESC, "price");
            case "name" -> Sort.by("name");
            default -> throw new BadRequestException("Invalid catalog order");
        };
        Query query = new Query();
        if (!search.isBlank()) {
            String text = Pattern.quote(search.strip());
            query.addCriteria(new Criteria().orOperator(Criteria.where("name").regex(text, "i"),
                    Criteria.where("category").regex(text, "i"), Criteria.where("description").regex(text, "i")));
        }
        if (!category.isBlank()) query.addCriteria(Criteria.where("category").is(category));
        if (available) query.addCriteria(Criteria.where("quantity").gt(0));
        PageRequest paging = PageRequest.of(page, size, order.and(Sort.by("_id")));
        long total = mongo.count(query, Product.class);
        return new PageImpl<>(mongo.find(query.with(paging), Product.class), paging, total);
    }

    public List<String> categories() {
        return mongo.findDistinct(new Query(), "category", Product.class, String.class).stream()
                .filter(category -> category != null && !category.isBlank()).sorted().toList();
    }

    public Product getProduct(String id) {
        requireId(id);
        return products.findById(id).orElse(null);
    }

    public Product addProduct(ProductDTO input) {
        validate(input);
        if (products.findByName(input.getName()).isPresent()) {
            throw new BadRequestException("Invalid Request. Product already exists.");
        }
        try {
            return products.save(new Product(input));
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product name already exists", e);
        }
    }

    @Transactional
    public Boolean updateProduct(String id, ProductDTO input) {
        requireId(id);
        validate(input);
        if (!products.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found");
        var query = Query.query(Criteria.where("_id").is(id).and("version").is(input.getVersion()));
        var changes = new Update().set("name", input.getName()).set("price", input.getPrice())
                .set("image", input.getImage()).set("quantity", input.getQuantity())
                .set("category", input.getCategory()).set("description", input.getDescription())
                .set("featured", input.isFeatured()).inc("version", 1);
        try {
            if (mongo.updateFirst(query, changes, Product.class).getModifiedCount() != 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Product changed; refresh its version");
            }
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product name already exists", e);
        }
        return true;
    }

    @Transactional
    public Boolean deleteProduct(String id) {
        return removeProduct(id, false, null);
    }

    @Transactional
    public Boolean deleteProduct(String id, Long version) {
        return removeProduct(id, true, version);
    }

    private boolean removeProduct(String id, boolean checkVersion, Long version) {
        requireId(id);
        Product product = products.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (checkVersion && !Objects.equals(product.getVersion(), version)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product changed; review before deleting");
        }
        if (mongo.exists(Query.query(Criteria.where("status").in(Order.ACTIVE)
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
        input.setName(input.getName().strip());
        if (input.getName().length() > 120 || input.getPrice().precision() > 15 || input.getPrice().scale() < -9
                || input.getPrice().scale() > 15 || input.getPrice().compareTo(new java.math.BigDecimal("9999999.99")) > 0
                || input.getDescription() != null && input.getDescription().length() > 2000
                || input.getCategory() != null && input.getCategory().length() > 50) {
            throw new BadRequestException("Product fields exceed their limits");
        }
        if (input.getCategory() != null) input.setCategory(input.getCategory().strip());
        String image = input.getImage();
        if (image != null && !image.isBlank() && !image.matches("/images/[a-zA-Z0-9_-]+\\.(webp|png|jpg|jpeg)")) {
            URI url = URI.create(image);
            if (image.length() > 1500 || url.getHost() == null || url.getUserInfo() != null
                    || !("https".equals(url.getScheme()) || "http".equals(url.getScheme()))) {
                throw new BadRequestException("Invalid image location");
            }
        }
        try {
            input.setPrice(input.getPrice().setScale(2, RoundingMode.UNNECESSARY));
            new Decimal128(input.getPrice());
        } catch (ArithmeticException | NumberFormatException e) {
            throw new BadRequestException("Product prices must use supported two-decimal precision");
        }
    }
}
