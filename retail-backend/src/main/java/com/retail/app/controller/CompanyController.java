package com.retail.app.controller;

import com.retail.app.model.Company;
import com.retail.app.service.CompanyService;
import com.retail.app.service.SafeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.retail.app.model.CashTransaction;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/companies")
@CrossOrigin(origins = "http://localhost:3000")
@RequiredArgsConstructor
public class CompanyController {

    private final CompanyService companyService;
    private final SafeService safeService;

    // 1. Bütün şirkətləri gətir (Filtr ilə)
    @GetMapping
    public List<Company> getAllCompanies(@RequestParam(required = false) Long storeId) {
        return companyService.getAllCompanies(storeId);
    }

    // 2. ID-yə görə şirkət gətir
    @GetMapping("/{id}")
    public ResponseEntity<Company> getCompanyById(@PathVariable Long id) {
        return ResponseEntity.ok(companyService.getCompanyById(id));
    }

    // 3. Yeni şirkət yarat
    @PostMapping
    public ResponseEntity<Company> createCompany(@RequestBody Company company) {
        return ResponseEntity.ok(companyService.createCompany(company));
    }

    // 4. Şirkət məlumatlarını yenilə
    @PutMapping("/{id}")
    public ResponseEntity<Company> updateCompany(@PathVariable Long id, @RequestBody Company company) {
        return ResponseEntity.ok(companyService.updateCompany(id, company));
    }

    // 5. Şirkəti sil
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCompany(@PathVariable Long id) {
        companyService.deleteCompany(id);
        return ResponseEntity.ok().build();
    }

    // --- YENİ MALIYYƏ ENDPOINTLƏRİ ---

    // 6. Şirkətə Ödəniş (Biz pul veririk -> Borc azalır, Kassa azalır)
    @PostMapping("/{id}/pay")
    public ResponseEntity<?> payToCompany(@PathVariable Long id, @RequestParam BigDecimal amount) {
        companyService.payToCompany(id, amount);
        return ResponseEntity.ok("Ödəniş uğurla edildi və kassadan çıxıldı.");

    }

    // 6.1 Admin kassasından şirkətə ödəniş (Borc azalır, filial kassasına toxunmur)
    // URL: POST /api/companies/{id}/pay-from-manager?amount=300&storeId=1
    @PostMapping("/{id}/pay-from-manager")
    public ResponseEntity<?> payFromManagerSafe(@PathVariable Long id,
                                                @RequestParam BigDecimal amount,
                                                @RequestParam(required = false) Long storeId) {
        try {
            safeService.payCompany(id, amount, storeId);
            return ResponseEntity.ok(Map.of("message", "Ödəniş Admin kassasından edildi."));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // 7. Mal Alışı (Nisyə mal alırıq -> Borc artır)
    @PostMapping("/{id}/debt")
    public ResponseEntity<?> increaseDebt(@PathVariable Long id, @RequestParam BigDecimal amount) {
        companyService.increaseDebt(id, amount);
        return ResponseEntity.ok("Borc artırıldı.");
    }

    // Şirkətə edilən ödənişləri gətir
    @GetMapping("/{id}/payments")
    public ResponseEntity<List<CashTransaction>> getCompanyPayments(@PathVariable Long id) {
        // Bu metod CompanyService-də olmalıdır.
        // Əgər yoxdursa, aşağıdakı Service koduna baxın.
        return ResponseEntity.ok(companyService.getCompanyPayments(id));
    }

}