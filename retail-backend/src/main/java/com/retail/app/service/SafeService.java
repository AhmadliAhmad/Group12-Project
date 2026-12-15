package com.retail.app.service;

import com.retail.app.model.CashTransaction;
import com.retail.app.model.Company;
import com.retail.app.model.SafeTransaction;
import com.retail.app.model.Store;
import com.retail.app.model.User;
import com.retail.app.model.enums.Role;
import com.retail.app.model.enums.SafeTransactionType;
import com.retail.app.model.enums.TransactionType;
import com.retail.app.repository.CashTransactionRepository;
import com.retail.app.repository.CompanyRepository;
import com.retail.app.repository.SafeTransactionRepository;
import com.retail.app.repository.StoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Admin kassası (seyf).
 *
 * - Kassa Transferi: filial kassasından pul çıxır (TRANSFER_OUT) və həmin filialın Admin kassasına girir.
 * - Şirkətə ödəniş: Admin kassasından çıxır və şirkətə olan borc azalır. Filial kassasına toxunmur,
 *   çünki o pul artıq transfer zamanı filial kassasından çıxıb.
 *
 * ADMIN istənilən filialla, MANAGER və MUDUR yalnız öz filialı ilə işləyə bilər.
 */
@Service
@RequiredArgsConstructor
public class SafeService {

    private final SafeTransactionRepository safeTransactionRepository;
    private final CashTransactionRepository cashTransactionRepository;
    private final CompanyRepository companyRepository;
    private final StoreRepository storeRepository;
    private final SecurityUtils securityUtils;

    // 1. Balans
    public BigDecimal getBalance(Long storeId) {
        Store store = resolveStore(securityUtils.getCurrentUser(), storeId);
        return safeTransactionRepository.calculateBalanceByStore(store.getId());
    }

    // 2. Tarixçə (Admin filtr verməsə bütün filiallar)
    public List<SafeTransaction> getHistory(Long storeId) {
        User user = securityUtils.getCurrentUser();
        if (user.getRole() == Role.ADMIN && storeId == null) {
            return safeTransactionRepository.findAllByOrderByDateDescIdDesc();
        }
        Store store = resolveStore(user, storeId);
        return safeTransactionRepository.findAllByStoreIdOrderByDateDescIdDesc(store.getId());
    }

    // 3. Kassa Transferi: filial kassası -> Admin kassası
    @Transactional
    public SafeTransaction transferFromCash(BigDecimal amount, Long storeId) {
        User user = securityUtils.getCurrentUser();
        Store store = resolveStore(user, storeId);
        requirePositive(amount);

        BigDecimal cashBalance = cashTransactionRepository.calculateTotalBalanceByStore(store.getId());
        if (amount.compareTo(cashBalance) > 0) {
            throw new RuntimeException("Kassada kifayət qədər pul yoxdur! (Balans: " + cashBalance + " AZN)");
        }

        CashTransaction out = new CashTransaction();
        out.setStore(store);
        out.setUser(user);
        out.setAmount(amount.negate());
        out.setType(TransactionType.TRANSFER_OUT);
        out.setDescription("Admin kassasına transfer");
        cashTransactionRepository.save(out);

        SafeTransaction in = new SafeTransaction();
        in.setStore(store);
        in.setUser(user);
        in.setAmount(amount);
        in.setType(SafeTransactionType.DEPOSIT);
        in.setDescription("Kassadan transfer: " + store.getName());
        return safeTransactionRepository.save(in);
    }

    // 4. Admin kassasından şirkətə ödəniş
    @Transactional
    public SafeTransaction payCompany(Long companyId, BigDecimal amount, Long storeId) {
        User user = securityUtils.getCurrentUser();
        Store store = resolveStore(user, storeId);
        requirePositive(amount);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new RuntimeException("Şirkət tapılmadı!"));
        if (company.getStore() != null && !company.getStore().getId().equals(store.getId())) {
            throw new RuntimeException("Bu şirkət seçilmiş filiala aid deyil!");
        }

        company.setCurrentDebt(company.getCurrentDebt().subtract(amount));
        companyRepository.save(company);

        SafeTransaction tx = new SafeTransaction();
        tx.setStore(store);
        tx.setUser(user);
        tx.setCompany(company);
        tx.setAmount(amount.negate());
        tx.setType(SafeTransactionType.COMPANY_PAYMENT);
        tx.setDescription("Şirkətə ödəniş (Admin kassası): " + company.getName());
        return safeTransactionRepository.save(tx);
    }

    // --- Köməkçi metodlar ---

    private Store resolveStore(User user, Long storeId) {
        if (user.getRole() == Role.ADMIN) {
            if (storeId != null) {
                return storeRepository.findById(storeId)
                        .orElseThrow(() -> new RuntimeException("Filial tapılmadı!"));
            }
            if (user.getStore() == null) {
                throw new RuntimeException("Filial seçilməlidir!");
            }
            return user.getStore();
        }

        if (user.getRole() == Role.MANAGER || user.getRole() == Role.MUDUR) {
            if (user.getStore() == null) {
                throw new RuntimeException("Siz heç bir filiala təhkim olunmamısınız!");
            }
            if (storeId != null && !storeId.equals(user.getStore().getId())) {
                throw new RuntimeException("Yalnız öz filialınızın Admin kassası ilə işləyə bilərsiniz!");
            }
            return user.getStore();
        }

        throw new RuntimeException("Səlahiyyətiniz yoxdur! Admin kassası yalnız Admin və Müdür üçündür.");
    }

    private void requirePositive(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("Məbləğ müsbət olmalıdır!");
        }
    }
}
