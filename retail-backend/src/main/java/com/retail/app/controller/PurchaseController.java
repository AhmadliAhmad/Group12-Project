package com.retail.app.controller;

import com.retail.app.dto.PurchaseHeaderDTO;
import com.retail.app.dto.PurchaseRequest;
import com.retail.app.model.PurchaseHeader;
import com.retail.app.service.PurchaseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List; // <--- List import olunmalıdır

@RestController
@RequestMapping("/api/purchases")
@RequiredArgsConstructor
@CrossOrigin("*") // Frontend-dən gələn sorğulara icazə
public class PurchaseController {

    private final PurchaseService purchaseService;

    // 1. Yeni Mal Alışı (POST)
    @PostMapping
    public ResponseEntity<PurchaseHeaderDTO> createPurchase(@RequestBody PurchaseRequest request) {
        return ResponseEntity.ok(purchaseService.createPurchase(request));
    }

    // 2. Bütün alışları gətir (GET) - BU METOD ÇATIŞMIRDI
    @GetMapping
    public ResponseEntity<List<PurchaseHeaderDTO>> getAll() { // DTO
        return ResponseEntity.ok(purchaseService.getAllPurchases());
    }
}