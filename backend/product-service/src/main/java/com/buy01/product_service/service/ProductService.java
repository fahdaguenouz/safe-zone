package com.buy01.product_service.service;

import com.buy01.product_service.repository.CategoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.buy01.product_service.dto.ProductRequest;
import com.buy01.product_service.dto.ProductResponse;
import com.buy01.product_service.event.ProductEventProducer;
import com.buy01.product_service.models.Product;
import com.buy01.product_service.repository.ProductRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductEventProducer productEventProducer;

    public ProductResponse createProduct(ProductRequest request, String sellerId) {
        requireCategory(request.category());

        Product product = Product.builder()
                .name(request.name())
                .description(request.description())
                .price(request.price())
                .stockQuantity(request.stockQuantity())
                .category(request.category())
                .sellerId(sellerId)
                .mediaIds(request.mediaIds().stream().distinct().toList())
                .createdAt(LocalDateTime.now())
                .build();

        Product saved = productRepository.save(product);
        saved.getMediaIds().forEach(id -> productEventProducer.publishImageAttached(id, sellerId));
        return mapToResponse(saved);
    }

    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public ProductResponse getProductById(String id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + id));
        return mapToResponse(product);
    }

    public List<ProductResponse> getProductsBySeller(String sellerId) {
        return productRepository.findBySellerId(sellerId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public void deleteProduct(String productId, String sellerId) {
        Product product = getOwnedProduct(productId, sellerId);

        productRepository.delete(product);
        log.info("Product {} successfully deleted from database.", productId);

        imagesOf(product).forEach(id -> productEventProducer.publishImageRemoved(id, sellerId));
    }

    public void updateProduct(String productId, ProductRequest request, String sellerId) {
        Product product = getOwnedProduct(productId, sellerId);
        requireCategory(request.category());

        List<String> oldImages = imagesOf(product);
        List<String> images = request.mediaIds().stream().distinct().toList();
        List<String> added = images.stream().filter(id -> !oldImages.contains(id)).toList();
        List<String> removed = oldImages.stream().filter(id -> !images.contains(id)).toList();

        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
        product.setCategory(request.category());
        product.setMediaIds(images);

        productRepository.save(product);
        added.forEach(id -> productEventProducer.publishImageAttached(id, sellerId));
        removed.forEach(id -> productEventProducer.publishImageRemoved(id, sellerId));
    }

    private Product getOwnedProduct(String productId, String sellerId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + productId));
        if (!product.getSellerId().equals(sellerId)) {
            throw new AccessDeniedException("Product " + productId + " belongs to another seller.");
        }
        return product;
    }

    private void requireCategory(String name) {
        if (!categoryRepository.existsByName(name)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "category: Unknown category");
        }
    }

    private static List<String> imagesOf(Product product) {
        return product.getMediaIds() == null ? List.of() : product.getMediaIds();
    }

    private ProductResponse mapToResponse(Product product) {
        return ProductResponse.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .price(product.getPrice())
                .stockQuantity(product.getStockQuantity())
                .category(product.getCategory())
                .sellerId(product.getSellerId())
                .mediaIds(product.getMediaIds())
                .createdAt(product.getCreatedAt())
                .build();
    }
}
