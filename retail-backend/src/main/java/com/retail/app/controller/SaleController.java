package com.retail.app.controller;

import com.retail.app.dto.CompleteReservationRequest;
import com.retail.app.dto.ReturnRequest;
import com.retail.app.dto.SaleRequest;
import com.retail.app.model.SaleHeader;
import com.retail.app.service.SaleService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/sales")
@CrossOrigin("*")
@RequiredArgsConstructor
public class SaleController {

    private final SaleService saleService;

    // 1. Bütün satışları gətir (Filial ID-yə görə filterləmə ilə)
    @GetMapping
    public List<SaleHeader> getAllSales(@RequestParam(required = false) Long storeId) {
        return saleService.getAllSales(storeId);
    }

    // 2. Yeni Satış
    @PostMapping
    public SaleHeader createSale(@RequestBody SaleRequest request) {
        return saleService.processSale(request);
    }

    // 3. Ləğv Et
    // URL: /api/sales/{id}/cancel
    @PostMapping("/{id}/cancel")
    public void cancelSale(@PathVariable Long id) {
        saleService.cancelSale(id);
    }

    // 4. Behi Tamamla
    @PostMapping("/complete-reservation")
    public SaleHeader completeReservation(@RequestBody CompleteReservationRequest request) {
        return saleService.completeReservation(request);
    }

    // 5. Çek Axtarışı (Query Param ilə: /api/sales/search?code=S-123)
    @GetMapping("/search")
    public SaleHeader getSaleByCode(@RequestParam String code) {
        return saleService.getSaleByCode(code);
    }

    // --- 6. YENİ ƏLAVƏ: Path Variable ilə Axtarış ---
    // Frontend məhz bu ünvanı çağırır: /api/sales/code/S-123
    @GetMapping("/code/{code}")
    public ResponseEntity<SaleHeader> getSaleByCodePath(@PathVariable String code) {
        return ResponseEntity.ok(saleService.getSaleByCode(code));
    }
    // -----------------------------------------------

    // 7. Qaytarma (Return)
    @PostMapping("/return")
    public SaleHeader processReturn(@RequestBody ReturnRequest request) {
        return saleService.processReturn(request);
    }

    // 8. Silmək (Admin üçün)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSale(@PathVariable Long id) {
        saleService.deleteSale(id);
        return ResponseEntity.ok().build();
    }
}


