package com.storebackend.productTests;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

import java.util.Optional;
import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import com.mongodb.client.result.UpdateResult;
import com.mongodb.client.result.DeleteResult;

import com.storebackend.entities.Product;
import com.storebackend.exceptions.BadRequestException;
import com.storebackend.models.ProductDTO;
import com.storebackend.repository.ProductRepository;
import com.storebackend.service.ProductService;

import static org.assertj.core.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private MongoTemplate mongo;
    private ProductService productService;

    @Test void rejectsNullDtosBeforeDatabaseAccess() {
        assertThatThrownBy(() -> productService.addProduct(null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> productService.updateProduct("id", null)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(productRepository, mongo);
    }

    @BeforeEach
    void setUp() {
        mongo = mock(MongoTemplate.class);
        productService = new ProductService(productRepository, mongo);
    }


    @Test
    void getProducts() {
        // When
        productService.getProducts("", "", "featured", false, 0, 24);
        //Then
        var query = ArgumentCaptor.forClass(Query.class);
        verify(mongo).find(query.capture(), eq(Product.class));
        assertThat(query.getValue().getLimit()).isEqualTo(24);
    }

    @Test void rejectsUnboundedCatalogRequestsAndUnsafeImages() {
        assertThatThrownBy(() -> productService.getProducts("", "", "name", false, 0, 101))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> productService.getProducts("", "", "bad", false, 0, 1))
                .isInstanceOf(BadRequestException.class);
        var invalid = new ProductDTO("Desk", BigDecimal.ONE, "javascript:alert(1)", 1);
        assertThatThrownBy(() -> productService.addProduct(invalid)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(productRepository, mongo);
    }

    @Test
    void getProductWhenExists() {
        // Given
        String productId = "123productTestId!!!";
        Product expectedProduct = new Product(
            productId,
            "TestProduct",
            new BigDecimal("999.0"),
            "http://linkimage.com",
            1
        );
        given(productRepository.findById(productId)).willReturn(Optional.of(expectedProduct));
        // When
        Product actualProduct = productService.getProduct(productId);
        // Then
        assertThat(actualProduct).isNotNull();
        assertThat(actualProduct).isEqualTo(expectedProduct);
    }

    @Test
    void getProductWhenDoesNotExist() {
        // Given
        String productId = "123productTestId!!!";
        given(productRepository.findById(productId)).willReturn(Optional.empty());
        // When
        Product actualProduct = productService.getProduct(productId);
        // Then
        assertThat(actualProduct).isNull();
    }

    @Test
    // @Disabled
    void addProductWhenValidData() {
        // Given
        ProductDTO productDTO = new ProductDTO(
            "TestProduct",
            new BigDecimal("999.0"),
            "http://linkimage.com",
            1
        );
        ArgumentCaptor<Product> productCaptor = ArgumentCaptor.forClass(Product.class);
        
        given(productRepository.findByName("TestProduct")).willReturn(Optional.empty());
        given(productRepository.save(productCaptor.capture())).willReturn(new Product(productDTO));

        // When
        Product addedProduct = productService.addProduct(productDTO);

        // Then
        Product capturedProduct = productCaptor.getValue();
        verify(productRepository).findByName("TestProduct");
        verify(productRepository).save(any(Product.class));
        
        assertThat(addedProduct).isNotNull();
        assertThat(addedProduct.getId()).isEqualTo(capturedProduct.getId());
    }

    @Test
    void addProductAlreadyExists() {
        ProductDTO existingProductDTO = new ProductDTO(
            "Test Product",
            new BigDecimal("366.0"),
            "http://imageLink.com",
            1
        );
        ProductDTO newProductDTO = new ProductDTO(
            "Test Product",
            new BigDecimal("450.0"),
            "http://newimagelink.com",
            1
        );

        Product existingProduct = new Product(existingProductDTO);
        // Given
        given(productRepository.findByName("Test Product")).willReturn(Optional.of(existingProduct));
        // Then
        assertThatThrownBy(() -> productService.addProduct(newProductDTO))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("Invalid Request.");
        
        verify(productRepository).findByName(existingProductDTO.getName());
    }

    @Test
    void addProductWhenInvalidData() {
        // Given
        ProductDTO productDTO = new ProductDTO(
            "TestProduct",
            new BigDecimal("-1.99"),
            "http://imagelink.com",
            1
        );
        
        // Then
        assertThatThrownBy(() -> productService.addProduct(productDTO))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("Invalid Request. Please check price and/or quantity values.");
    }

    @Test
    void deleteProductSuccess() {
        // Given
        String productId = "123productTestId!!!";
        given(productRepository.findById(productId)).willReturn(Optional.of(new Product()));
        given(mongo.remove(any(Query.class), eq(Product.class))).willReturn(DeleteResult.acknowledged(1));
        // When 
        Boolean result = productService.deleteProduct(productId);
        // Then
        verify(mongo).remove(any(Query.class), eq(Product.class));
        assertThat(result).isTrue();
    }

    @Test 
    void deleteProductWrongId() {
        assertThatThrownBy(() -> productService.deleteProduct(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Product ID cannot be null or empty");
    }

    @Test
    void deleteProductNotFound() {
        String productId = "456";
        given(productRepository.findById(productId)).willReturn(Optional.empty());

        // When and Then
        assertThatThrownBy(() -> productService.deleteProduct(productId))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("404 NOT_FOUND");
    }
    @Test
    void updateProductWhenValidData() {
        // Given
        String productId = "123productTestId!!!";
        Product existingProduct = new Product(
            productId, 
            "Test Product",
            new BigDecimal("367.0"),
            "http://imageLink.com",
            2
        );
        ProductDTO updatedDTO = new ProductDTO(
            "Updated Test Product",
            new BigDecimal("366.0"),
            "http://imageLink.com",
            1
        );
        given(productRepository.existsById(productId)).willReturn(true);
        given(mongo.updateFirst(any(Query.class), any(Update.class), eq(Product.class))).willReturn(UpdateResult.acknowledged(1, 1L, null));
        // When
        productService.updateProduct(productId, updatedDTO);
        // Then
        verify(productRepository).existsById(productId);
        verify(mongo).updateFirst(any(Query.class), any(Update.class), eq(Product.class));
        verify(productRepository, never()).save(any());
    }

    @Test 
    void updateProductWhenDoesNotExist() {
        // Given
        String productId = "123productTestId!!!";
        ProductDTO updateDTO = new ProductDTO(
            productId, 
            new BigDecimal("367.0"),
            "http://imageLink.com",
            1    
        );

        // Then
        assertThatThrownBy(() -> productService.updateProduct(productId, updateDTO))
            .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
            .hasMessageContaining("404 NOT_FOUND");

        verify(productRepository).existsById(productId);
    }

    @Test
    void updateProductWhenInvalidData() {
        String productId = "123productTestId!!!";
        ProductDTO updatedDTO = new ProductDTO(
            productId, 
            new BigDecimal("-367.0"),
            "http://imageLink.com",
            -10    
        );
        assertThatThrownBy(() -> productService.updateProduct(productId, updatedDTO))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("Invalid Request.");
    }
}
