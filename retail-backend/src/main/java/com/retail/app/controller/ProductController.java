package com.retail.app.controller;

import com.retail.app.dto.ProductHistoryDTO;
import com.retail.app.dto.ProductRequest;
import com.retail.app.model.Product;
import com.retail.app.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@CrossOrigin("*")
public class ProductController {

    private final ProductService productService;

    // 1. GET: Məhsulları gətir
    @GetMapping
    public ResponseEntity<List<Product>> getAllProducts(@RequestParam(required = false) Long storeId) {
        return ResponseEntity.ok(productService.getAllProducts(storeId));
    }

    // 2. POST: Yeni məhsul yarat
    @PostMapping
    public ResponseEntity<Product> createProduct(@RequestBody ProductRequest product) {
        return ResponseEntity.ok(productService.createProduct(product));
    }

    // ✅ 3. PUT: Məhsulu Yenilə (EDIT problemi burada həll olunur)
    // Sizin "update" edərkən aldığınız xəta bu metodun olmamasından qaynaqlana bilər.
    @PutMapping("/{id}")
    public ResponseEntity<Product> updateProduct(@PathVariable Long id, @RequestBody Product product) {
        return ResponseEntity.ok(productService.updateProduct(id, product));
    }

    // 4. PUT: Stoku əl ilə dəyiş
    @PutMapping("/{id}/stock")
    public ResponseEntity<Product> updateStock(@PathVariable Long id, @RequestParam int change) {
        return ResponseEntity.ok(productService.updateStock(id, change));
    }

    // 5. DELETE: Məhsulu sil
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    // 6. GET: Tarixçə
    @GetMapping("/{id}/history")
    public ResponseEntity<List<ProductHistoryDTO>> getProductHistory(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductHistory(id));
    }
}