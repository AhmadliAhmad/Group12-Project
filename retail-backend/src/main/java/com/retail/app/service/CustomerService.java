package com.retail.app.service;

import com.retail.app.dto.CustomerHistoryDto;
import com.retail.app.model.CashTransaction;
import com.retail.app.model.Customer;
import com.retail.app.model.SaleHeader;
import com.retail.app.model.Store;
import com.retail.app.model.User;
import com.retail.app.model.enums.Role;
import com.retail.app.model.enums.TransactionType;
import com.retail.app.repository.CashTransactionRepository;
import com.retail.app.repository.CustomerRepository;
import com.retail.app.repository.SaleHeaderRepository;
import com.retail.app.repository.StoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final StoreRepository storeRepository;
    private final CashTransactionRepository cashTransactionRepository;
    private final SaleHeaderRepository saleHeaderRepository;
    private final SecurityUtils securityUtils;

    // --- 1. BÜTÜN MÜŞTƏRİLƏRİ GƏTİR ---
    public List<Customer> getAllCustomers(Long filterStoreId) {
        User currentUser = securityUtils.getCurrentUser();
        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getStore().getId().equals(1L);

        // A) İşçi -> Yalnız öz mağazasını görsün
        if (!isHeadOfficeOrAdmin) {
            return customerRepository.findAllByStoreId(currentUser.getStore().getId());
        }

        // B) Admin (Filtr seçibsə)
        if (filterStoreId != null) {
            return customerRepository.findAllByStoreId(filterStoreId);
        }

        // C) Admin (Hamısı)
        return customerRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    // --- 2. TƏK MÜŞTƏRİNİ GƏTİR ---
    public Customer getCustomerById(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Müştəri tapılmadı ID: " + id));

        User currentUser = securityUtils.getCurrentUser();
        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getStore().getId().equals(1L);

        // Təhlükəsizlik
        if (!isHeadOfficeOrAdmin) {
            if (customer.getStore() == null || !customer.getStore().getId().equals(currentUser.getStore().getId())) {
                throw new RuntimeException("Səlahiyyətiniz yoxdur! Bu müştəri sizin mağazaya aid deyil.");
            }
        }
        return customer;
    }

    // --- 3. YENİ MÜŞTƏRİ YARAT ---
    public Customer createCustomer(Customer customer) {
        User currentUser = securityUtils.getCurrentUser();
        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getStore().getId().equals(1L);

        Store targetStore = currentUser.getStore();

        if (isHeadOfficeOrAdmin && customer.getStore() != null && customer.getStore().getId() != null) {
            targetStore = storeRepository.findById(customer.getStore().getId())
                    .orElseThrow(() -> new RuntimeException("Seçilən mağaza tapılmadı!"));
        }

        if (targetStore == null) {
            throw new RuntimeException("Müştəri yaratmaq üçün mağaza seçilməlidir!");
        }

        if (customer.getPhoneNumber() != null &&
                customerRepository.findByPhoneNumber(customer.getPhoneNumber()).isPresent()) {
            throw new RuntimeException("Bu nömrə ilə müştəri artıq mövcuddur.");
        }

        customer.setStore(targetStore);
        if (customer.getCurrentDebt() == null) {
            customer.setCurrentDebt(BigDecimal.ZERO);
        }

        return customerRepository.save(customer);
    }

    // --- 4. MÜŞTƏRİNİ YENİLƏ (DÜZƏLİŞ) ---
    public Customer updateCustomer(Long id, Customer updatedData) {
        Customer existingCustomer = getCustomerById(id);

        existingCustomer.setFullName(updatedData.getFullName());
        existingCustomer.setPhoneNumber(updatedData.getPhoneNumber());

        User currentUser = securityUtils.getCurrentUser();
        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getStore().getId().equals(1L);

        // Filial dəyişimi (Yalnız Admin)
        if (isHeadOfficeOrAdmin && updatedData.getStore() != null && updatedData.getStore().getId() != null) {
            Store newStore = storeRepository.findById(updatedData.getStore().getId()).orElse(existingCustomer.getStore());
            existingCustomer.setStore(newStore);
        }

        // ✅ YENİ: MANUAL BORC DÜZƏLİŞİ (Yalnız Admin)
        // Əgər Frontend-dən cari borc gəlibsə, onu bazaya yazırıq.
        if (updatedData.getCurrentDebt() != null) {
            // Təhlükəsizlik: Yalnız Admin borcu əl ilə dəyişə bilər
            if (isHeadOfficeOrAdmin || currentUser.getRole() == Role.ADMIN) {
                existingCustomer.setCurrentDebt(updatedData.getCurrentDebt());
            }
        }

        return customerRepository.save(existingCustomer);
    }

    // --- 5. SİL (SOFT DELETE) ---
    public void deleteCustomer(Long id) {
        Customer customer = getCustomerById(id);
        customerRepository.delete(customer);
    }

    // --- 6. SİLİNMİŞİ QAYTAR ---
    public void restoreCustomer(Long id) {
        Customer customer = customerRepository.findByIdRaw(id)
                .orElseThrow(() -> new RuntimeException("Müştəri tapılmadı"));

        User currentUser = securityUtils.getCurrentUser();
        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getStore().getId().equals(1L);

        if (!isHeadOfficeOrAdmin) {
            if (customer.getStore() == null || !customer.getStore().getId().equals(currentUser.getStore().getId())) {
                throw new RuntimeException("Səlahiyyətiniz yoxdur!");
            }
        }

        customer.setDeleted(false);
        customerRepository.save(customer);
    }

    // --- 7. MÜŞTƏRİ BORC ÖDƏNİŞİ ---
    @Transactional
    public void payDebt(Long customerId, BigDecimal amount) {
        User currentUser = securityUtils.getCurrentUser();

        // Satıcı borc silə bilməz
        if (currentUser.getRole() == Role.SELLER) {
            throw new RuntimeException("Səlahiyyətiniz yoxdur! Yalnız Müdür və ya Admin edə bilər.");
        }

        Customer customer = getCustomerById(customerId);

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("Məbləğ müsbət olmalıdır!");
        }

        if (customer.getCurrentDebt() == null) {
            customer.setCurrentDebt(BigDecimal.ZERO);
        }

        customer.setCurrentDebt(customer.getCurrentDebt().subtract(amount));
        customerRepository.save(customer);

        // Kassa Mədaxili Yaratmaq (Bu əməliyyat tarixçəyə düşəcək)
        CashTransaction tx = new CashTransaction();
        tx.setAmount(amount);
        tx.setType(TransactionType.INCOME);
        tx.setDescription("Müştəri Ödənişi: " + customer.getFullName());
        tx.setStore(customer.getStore());
        tx.setUser(currentUser);
        tx.setRelatedEntityId(customer.getId());

        cashTransactionRepository.save(tx);
    }

    // --- 8. MÜŞTƏRİ TARİXÇƏSİ (SATIŞ + ÖDƏNİŞ) ---
    public List<CustomerHistoryDto> getCustomerHistory(Long customerId) {
        List<CustomerHistoryDto> history = new ArrayList<>();

        // A) SATIŞLARI GƏTİR
        List<SaleHeader> sales = saleHeaderRepository.findAllByCustomer_Id(customerId);

        for (SaleHeader s : sales) {
            history.add(new CustomerHistoryDto(
                    s.getId(),
                    s.getDate(),
                    s.getReceiptCode(),
                    "SATIŞ",
                    s.getTotalAmount(), // Satış cəmi (Borc artırır)
                    s.getPaidAmount(),  // O an ödənilən (Varsa)
                    s.getUser() != null ? s.getUser().getFullName() : "Sistem"
            ));
        }

        // B) KASSA ÖDƏNİŞLƏRİNİ GƏTİR (Sonradan edilən ödənişlər)
        List<CashTransaction> payments = cashTransactionRepository.findAllByRelatedEntityId(customerId);

        for (CashTransaction p : payments) {
            // Yalnız Mədaxil (INCOME) tipli əməliyyatlar ödəniş sayılır
            if (p.getType() == TransactionType.INCOME) {

                LocalDateTime txDate = (p.getDate() != null) ? p.getDate() : LocalDateTime.now();

                history.add(new CustomerHistoryDto(
                        p.getId(),
                        txDate,
                        "KASSA-" + p.getId(),
                        "ÖDƏNİŞ",
                        BigDecimal.ZERO,   // Satış deyil
                        p.getAmount(),     // Ödənilən məbləğ
                        p.getUser() != null ? p.getUser().getFullName() : "Kassir"
                ));
            }
        }

        // C) TARİXƏ GÖRƏ SIRALA (Ən yenilər yuxarıda)
        history.sort(Comparator.comparing(CustomerHistoryDto::getDate).reversed());

        return history;
    }
}