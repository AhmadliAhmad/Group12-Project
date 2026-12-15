package com.retail.app.controller;

import com.retail.app.dto.TransactionRequest;
import com.retail.app.model.CashTransaction;
import com.retail.app.service.FinanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/finance")
@RequiredArgsConstructor
@CrossOrigin("*") // Frontend-in (React) qoşulması üçün icazə
public class FinanceController {

    private final FinanceService financeService;

    // 1. Balansı Gətir
    // URL: GET /api/finance/balance
    @GetMapping("/balance")
    public BigDecimal getBalance() {
        return financeService.getCurrentBalance();
    }

    // 2. Tarixçəni Gətir (Admin üçün filtr parametri ilə)
    // URL: GET /api/finance?storeId=1
    @GetMapping
    public List<CashTransaction> getAllTransactions(@RequestParam(required = false) Long storeId) {
        return financeService.getAllTransactions(storeId);
    }

    // 3. Yeni Əməliyyat (Mədaxil / Məxaric)
    // URL: POST /api/finance/transaction
    @PostMapping("/transaction")
    public CashTransaction createTransaction(@RequestBody TransactionRequest request) {
        return financeService.createTransaction(request);
    }

    // --- YENİ ƏLAVƏ: Silmə Funksiyası ---
    // URL: DELETE /api/finance/{id}
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteTransaction(@PathVariable Long id) {
        try {
            financeService.deleteTransaction(id);
            return ResponseEntity.ok("Əməliyyat uğurla silindi");
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}