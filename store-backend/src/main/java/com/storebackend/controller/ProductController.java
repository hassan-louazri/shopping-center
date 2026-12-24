package com.storebackend.controller;

import com.storebackend.entities.Product;
import com.storebackend.models.ProductDTO;
import com.storebackend.service.ProductService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<List<Product>> getProducts(@RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String category, @RequestParam(defaultValue = "featured") String sort,
            @RequestParam(defaultValue = "false") boolean available, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size) {
        var result = productService.getProducts(q, category, sort, available, page, size);
        return ResponseEntity.ok().header("X-Total-Count", Long.toString(result.getTotalElements()))
                .body(result.getContent());
    }

    @GetMapping("/{id}")
    public Product getProduct(@PathVariable String id) {
        Product product = productService.getProduct(id);
        if (product == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found");
        return product;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ADMIN')")
    public Product createProduct(@RequestBody ProductDTO productDTO) {
        return productService.addProduct(productDTO);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Void> updateProduct(@PathVariable String id, @RequestBody ProductDTO productDTO) {
        productService.updateProduct(id, productDTO);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Void> deleteProduct(@PathVariable String id, @RequestParam(required = false) String version) {
        if (version == null) productService.deleteProduct(id);
        else productService.deleteProduct(id, "legacy".equals(version) ? null : Long.valueOf(version));
        return ResponseEntity.noContent().build();
    }
}
