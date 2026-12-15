package com.retail.app.controller;

import com.retail.app.dto.CustomerHistoryDto;
import com.retail.app.model.Customer;
import com.retail.app.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal; // <-- YENİ IMPORT
import java.util.List;

@RestController
@RequestMapping("/api/customers")
@CrossOrigin(origins = "http://localhost:3000")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    @GetMapping
    public List<Customer> getAllCustomers(@RequestParam(required = false) Long storeId) {
        return customerService.getAllCustomers(storeId);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Customer> getCustomerById(@PathVariable Long id) {
        return ResponseEntity.ok(customerService.getCustomerById(id));
    }

    @PostMapping
    public Customer createCustomer(@RequestBody Customer customer) {
        return customerService.createCustomer(customer);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Customer> updateCustomer(@PathVariable Long id, @RequestBody Customer customer) {
        return ResponseEntity.ok(customerService.updateCustomer(id, customer));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCustomer(@PathVariable Long id) {
        customerService.deleteCustomer(id);
        return ResponseEntity.noContent().build();
    }

    // NEW: Endpoint to restore a deleted customer
    @PutMapping("/{id}/restore")
    public ResponseEntity<Void> restoreCustomer(@PathVariable Long id) {
        customerService.restoreCustomer(id);
        return ResponseEntity.ok().build();
    }

    // --- YENİ ENDPOINT: BORC ÖDƏNİŞİ ---
    @PostMapping("/{id}/pay")
    public ResponseEntity<?> payDebt(@PathVariable Long id, @RequestParam BigDecimal amount) {
        customerService.payDebt(id, amount);
        return ResponseEntity.ok("Ödəniş uğurla qəbul edildi.");
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<CustomerHistoryDto>> getCustomerHistory(@PathVariable Long id) {
        return ResponseEntity.ok(customerService.getCustomerHistory(id));
    }
}