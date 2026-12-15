package com.retail.app.controller;

import com.retail.app.dto.TransactionRequest;
import com.retail.app.model.CashTransaction;
import com.retail.app.model.SafeTransaction;
import com.retail.app.service.FinanceService;
import com.retail.app.service.SafeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finance")
@RequiredArgsConstructor
@CrossOrigin("*") // Frontend-in (React) qoşulması üçün icazə
public class FinanceController {

    private final FinanceService financeService;
    private final SafeService safeService;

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

    // --- ADMIN KASSASI ---

    // URL: GET /api/finance/manager-balance?storeId=1
    @GetMapping("/manager-balance")
    public ResponseEntity<?> getManagerBalance(@RequestParam(required = false) Long storeId) {
        try {
            return ResponseEntity.ok(safeService.getBalance(storeId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // URL: GET /api/finance/manager-safe?storeId=1 (Admin kassası tarixçəsi)
    @GetMapping("/manager-safe")
    public ResponseEntity<?> getManagerSafeHistory(@RequestParam(required = false) Long storeId) {
        try {
            List<SafeTransaction> history = safeService.getHistory(storeId);
            return ResponseEntity.ok(history);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // Kassa Transferi: filial kassası -> Admin kassası
    // URL: POST /api/finance/transfer-to-manager?amount=500&storeId=1
    @PostMapping("/transfer-to-manager")
    public ResponseEntity<?> transferToManager(@RequestParam BigDecimal amount,
                                               @RequestParam(required = false) Long storeId) {
        try {
            return ResponseEntity.ok(safeService.transferFromCash(amount, storeId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // Əməliyyatı redaktə et (yalnız əl ilə daxil edilmiş Mədaxil / Məxaric)
    // URL: PUT /api/finance/{id}
    @PutMapping("/{id}")
    public ResponseEntity<?> updateTransaction(@PathVariable Long id, @RequestBody TransactionRequest request) {
        try {
            return ResponseEntity.ok(financeService.updateTransaction(id, request));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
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