package com.buy01.product_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.buy01.product_service.dto.ProductRequest;
import com.buy01.product_service.event.ProductEventProducer;
import com.buy01.product_service.models.Product;
import com.buy01.product_service.repository.CategoryRepository;
import com.buy01.product_service.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

class ProductServiceTests {

    private final ProductRepository products = mock(ProductRepository.class);
    private final CategoryRepository categories = mock(CategoryRepository.class);
    private final ProductEventProducer events = mock(ProductEventProducer.class);
    private final ProductService service = new ProductService(products, categories, events);

    private Product product;

    @BeforeEach
    void setUp() {
        product = Product.builder().id("p1").sellerId("seller").mediaIds(List.of("A", "B", "C")).build();
        when(products.findById("p1")).thenReturn(Optional.of(product));
        when(products.save(any())).thenAnswer(call -> call.getArgument(0));
        when(categories.existsByName("Books")).thenReturn(true);
    }

    private static ProductRequest request(String... images) {
        return new ProductRequest("Name", "Text", BigDecimal.TEN, 1, "Books", List.of(images));
    }

    @Test
    void removingTheMiddleImageDeletesOnlyThatImage() {
        service.updateProduct("p1", request("A", "C"), "seller");

        assertEquals(List.of("A", "C"), product.getMediaIds());
        verify(events).publishImageRemoved("B", "seller");
        verifyNoMoreInteractions(events);
    }

    @Test
    void replacingTheSecondImageKeepsTheOrder() {
        service.updateProduct("p1", request("A", "D", "C"), "seller");

        assertEquals(List.of("A", "D", "C"), product.getMediaIds());
        verify(events).publishImageAttached("D", "seller");
        verify(events).publishImageRemoved("B", "seller");
    }

    @Test
    void whenSavingFailsNoImageIsTouched() {
        when(products.save(any())).thenThrow(new IllegalStateException("database down"));

        assertThrows(IllegalStateException.class,
                () -> service.updateProduct("p1", request("A", "D"), "seller"));
        verifyNoInteractions(events);
    }

    @Test
    void anotherSellerCannotUpdateOrDelete() {
        assertThrows(AccessDeniedException.class, () -> service.updateProduct("p1", request("A"), "other"));
        assertThrows(AccessDeniedException.class, () -> service.deleteProduct("p1", "other"));
        verify(products, never()).delete(any());
        verifyNoInteractions(events);
    }

    @Test
    void deletingAProductDeletesItsImages() {
        service.deleteProduct("p1", "seller");
        List.of("A", "B", "C").forEach(id -> verify(events).publishImageRemoved(id, "seller"));
    }

    @Test
    void unknownCategoryIsRefused() {
        var bad = new ProductRequest("Name", "Text", BigDecimal.TEN, 1, "Nope", List.of("A"));
        assertThrows(ResponseStatusException.class, () -> service.createProduct(bad, "seller"));
    }

    @Test
    void getProductByIdThrowsWhenMissing() {
        when(products.findById("gone")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.getProductById("gone"));
    }

    @Test
    void createProductDeduplicatesImages() {
        var req = new ProductRequest("Name", "Text", BigDecimal.TEN, 1, "Books", List.of("X", "X", "Y"));
        service.createProduct(req, "seller");

        verify(products).save(any());
        verify(events).publishImageAttached("X", "seller");
        verify(events).publishImageAttached("Y", "seller");
        verifyNoMoreInteractions(events);
    }

    @Test
    void updateProductWithSameImagesTriggersNoEvents() {
        service.updateProduct("p1", request("A", "B", "C"), "seller");

        verify(products).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void deleteNonExistentProductThrows() {
        when(products.findById("gone")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.deleteProduct("gone", "seller"));
    }
}
