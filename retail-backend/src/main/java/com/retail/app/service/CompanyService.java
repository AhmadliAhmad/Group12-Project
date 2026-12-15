package com.retail.app.service;

import com.retail.app.model.CashTransaction;
import com.retail.app.model.Company;
import com.retail.app.model.SafeTransaction;
import com.retail.app.model.Store;
import com.retail.app.model.User;
import com.retail.app.model.enums.ExpenseCategory;
import com.retail.app.model.enums.Role;
import com.retail.app.model.enums.TransactionType;
import com.retail.app.repository.CashTransactionRepository;
import com.retail.app.repository.CompanyRepository;
import com.retail.app.repository.SafeTransactionRepository;
import com.retail.app.repository.StoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final StoreRepository storeRepository;
    private final CashTransactionRepository cashTransactionRepository;
    private final SafeTransactionRepository safeTransactionRepository;
    private final SecurityUtils securityUtils;

    // --- 1. SİYAHI (FİLİALA GÖRƏ) ---
    public List<Company> getAllCompanies(Long filterStoreId) {
        User currentUser = securityUtils.getCurrentUser();

        // Admin və ya Baş Ofis hər şeyi görür
        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getStore().getId().equals(1L);

        if (!isHeadOfficeOrAdmin) {
            // Müdür və Satıcı yalnız öz filialının şirkətlərini görür
            return companyRepository.findAllByStoreId(currentUser.getStore().getId());
        }

        // Admin filtr ilə istədiyini görə bilər
        if (filterStoreId != null) {
            return companyRepository.findAllByStoreId(filterStoreId);
        }
        return companyRepository.findAll();
    }

    // --- 2. TƏK ŞİRKƏTİ GƏTİR ---
    public Company getCompanyById(Long id) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Şirkət tapılmadı ID: " + id));

        User currentUser = securityUtils.getCurrentUser();
        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getStore().getId().equals(1L);

        if (!isHeadOfficeOrAdmin) {
            if (company.getStore() != null && !company.getStore().getId().equals(currentUser.getStore().getId())) {
                throw new RuntimeException("Bu şirkət sizin filiala aid deyil.");
            }
        }
        return company;
    }

    // --- 3. YENİ ŞİRKƏT YARAT ---
    @Transactional
    public Company createCompany(Company company) {
        User currentUser = securityUtils.getCurrentUser();
        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getStore().getId().equals(1L);

        Store targetStore = currentUser.getStore();

        if (isHeadOfficeOrAdmin && company.getStore() != null && company.getStore().getId() != null) {
            targetStore = storeRepository.findById(company.getStore().getId())
                    .orElseThrow(() -> new RuntimeException("Seçilən filial tapılmadı!"));
        }

        if (targetStore == null) {
            throw new RuntimeException("Filial seçilməlidir!");
        }

        company.setStore(targetStore);
        if (company.getCurrentDebt() == null) {
            company.setCurrentDebt(BigDecimal.ZERO);
        }

        return companyRepository.save(company);
    }

    // --- 4. YENİLƏ (DÜZƏLİŞ) ---
    @Transactional
    public Company updateCompany(Long id, Company updatedData) {
        Company existingCompany = getCompanyById(id); // Yuxarıdakı yoxlamadan keçir

        existingCompany.setName(updatedData.getName());
        existingCompany.setPhone(updatedData.getPhone());
        existingCompany.setDescription(updatedData.getDescription());

        User currentUser = securityUtils.getCurrentUser();
        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getStore().getId().equals(1L);

        // Filialı dəyişmək (Yalnız Admin)
        if (isHeadOfficeOrAdmin && updatedData.getStore() != null && updatedData.getStore().getId() != null) {
            Store newStore = storeRepository.findById(updatedData.getStore().getId()).orElse(existingCompany.getStore());
            existingCompany.setStore(newStore);
        }

        // ✅ YENİ: MANUAL BORC DÜZƏLİŞİ (Yalnız Admin)
        // Əgər Frontend-dən cari borc gəlibsə, onu bazaya yazırıq.
        if (updatedData.getCurrentDebt() != null) {
            // Təhlükəsizlik: Yalnız Admin borcu əl ilə dəyişə bilər
            if (isHeadOfficeOrAdmin || currentUser.getRole() == Role.ADMIN) {
                existingCompany.setCurrentDebt(updatedData.getCurrentDebt());
            }
        }

        return companyRepository.save(existingCompany);
    }

    // --- 5. SİL ---
    @Transactional
    public void deleteCompany(Long id) {
        Company company = getCompanyById(id);
        companyRepository.delete(company);
    }

    // --- 6. ŞİRKƏTƏ ÖDƏNİŞ ET ---
    @Transactional
    public void payToCompany(Long id, BigDecimal amount) {
        User currentUser = securityUtils.getCurrentUser();

        if (currentUser.getRole() == Role.SELLER) {
            throw new RuntimeException("Səlahiyyətiniz yoxdur! Satıcı şirkətə ödəniş edə bilməz.");
        }

        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Şirkət tapılmadı!"));

        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getStore().getId().equals(1L);

        if (!isHeadOfficeOrAdmin) {
            if (company.getStore() != null && !company.getStore().getId().equals(currentUser.getStore().getId())) {
                throw new RuntimeException("Siz yalnız öz filialınızın şirkətinə ödəniş edə bilərsiniz!");
            }
        }

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("Məbləğ müsbət olmalıdır!");
        }

        if (company.getCurrentDebt() == null) {
            company.setCurrentDebt(BigDecimal.ZERO);
        }
        company.setCurrentDebt(company.getCurrentDebt().subtract(amount));
        companyRepository.save(company);

        CashTransaction tx = new CashTransaction();
        tx.setAmount(amount.negate());
        tx.setType(TransactionType.EXPENSE);
        tx.setExpenseCategory(ExpenseCategory.COMPANY_PAYMENT);
        tx.setRelatedEntityId(company.getId());
        tx.setDescription("Şirkətə Ödəniş: " + company.getName());
        tx.setStore(currentUser.getStore());
        tx.setUser(currentUser);
        tx.setDate(LocalDateTime.now());

        cashTransactionRepository.save(tx);
    }

    // --- 7. BORCU ARTIR ---
    @Transactional
    public void increaseDebt(Long id, BigDecimal amount) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Şirkət tapılmadı"));

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("Məbləğ müsbət olmalıdır!");
        }

        if (company.getCurrentDebt() == null) {
            company.setCurrentDebt(BigDecimal.ZERO);
        }

        company.setCurrentDebt(company.getCurrentDebt().add(amount));
        companyRepository.save(company);
    }

    // --- 8. TARİXÇƏ ---
    public List<CashTransaction> getCompanyPayments(Long companyId) {
        Company company = companyRepository.findById(companyId).orElseThrow();
        List<CashTransaction> payments = new ArrayList<>(cashTransactionRepository.findAllByDescriptionContaining(company.getName()));

        // Admin kassasından edilən ödənişlər də tarixçədə görünsün (yalnız göstərmək üçün, bazaya yazılmır)
        for (SafeTransaction s : safeTransactionRepository.findAllByCompanyId(companyId)) {
            CashTransaction view = new CashTransaction();
            view.setId(-s.getId()); // Kassa əməliyyatları ilə toqquşmasın
            view.setAmount(s.getAmount());
            view.setType(TransactionType.EXPENSE);
            view.setExpenseCategory(ExpenseCategory.COMPANY_PAYMENT);
            view.setDescription(s.getDescription());
            view.setStore(s.getStore());
            view.setUser(s.getUser());
            view.setDate(s.getDate());
            payments.add(view);
        }
        return payments;
    }
}