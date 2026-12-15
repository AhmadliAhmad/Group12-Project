package com.retail.app.controller;

import com.retail.app.dto.TransferRequest;
import com.retail.app.model.TransferHeader;
import com.retail.app.model.User;
import com.retail.app.service.SecurityUtils;
import com.retail.app.service.TransferService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;
    private  final SecurityUtils securityUtils;

    // 1. Yeni Transfer Yarat (Mal Göndər)
    @PostMapping("/create")
    public ResponseEntity<?> createTransfer(@RequestBody TransferRequest request) {
        transferService.createTransfer(request);
        return ResponseEntity.ok(Map.of("message", "Transfer uğurla göndərildi"));
    }

    // 2. Gələn Transferləri Gör
    @GetMapping("/incoming")
    public ResponseEntity<List<TransferHeader>> getIncomingTransfers() {
        return ResponseEntity.ok(transferService.getIncomingTransfers());
    }

    // 3. Transferi Qəbul Et (Stoka vur)
    @PostMapping("/accept/{id}")
    public ResponseEntity<?> acceptTransfer(@PathVariable Long id) {
        transferService.acceptTransfer(id);
        return ResponseEntity.ok(Map.of("message", "Transfer qəbul edildi"));
    }

    // 4. Mağazalar arası borc ödənişi
    @PostMapping("/pay-debt")
    public ResponseEntity<?> payStoreDebt(@RequestParam Long toStoreId, @RequestParam BigDecimal amount) {
        transferService.payStoreDebt(toStoreId, amount);
        return ResponseEntity.ok(Map.of("message", "Ödəniş edildi"));
    }

    @GetMapping("/debt/{targetStoreId}")
    public ResponseEntity<BigDecimal> getDebtToStore(@PathVariable Long targetStoreId) {
        User user = securityUtils.getCurrentUser();
        // Mənim (user.store) hədəf mağazaya (targetStoreId) olan borcum
        BigDecimal debt = transferService.getBalanceBetweenStores(user.getStore().getId(), targetStoreId);
        return ResponseEntity.ok(debt);
    }
}