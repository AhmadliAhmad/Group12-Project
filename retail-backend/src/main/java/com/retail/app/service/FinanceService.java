package com.retail.app.service;

import com.retail.app.dto.TransactionRequest;
import com.retail.app.model.CashTransaction;
import com.retail.app.model.Store;
import com.retail.app.model.User;
import com.retail.app.model.enums.Role;
import com.retail.app.model.enums.TransactionType;
import com.retail.app.repository.CashTransactionRepository;
import com.retail.app.repository.StoreRepository;
import com.retail.app.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FinanceService {

    private final CashTransactionRepository cashTransactionRepository;
    private final StoreRepository storeRepository;
    private final UserRepository userRepository;
    private final SecurityUtils securityUtils;

    // 1. Balansı gətir (Cari mağaza üzrə)
    public BigDecimal getCurrentBalance() {
        User currentUser = securityUtils.getCurrentUser();

        if (currentUser.getStore() == null) {
            return BigDecimal.ZERO;
        }

        return cashTransactionRepository.calculateTotalBalanceByStore(currentUser.getStore().getId());
    }

    // 2. Tarixçəni gətir (Filial filteri ilə)
    public List<CashTransaction> getAllTransactions(Long filterStoreId) {
        User currentUser = securityUtils.getCurrentUser();

        // Admin yoxlanışı
        boolean isAdmin = currentUser.getRole() == Role.ADMIN ||
                (currentUser.getStore() != null && currentUser.getStore().getId().equals(1L));

        if (!isAdmin) {
            // İşçidirsə, məcburən öz mağazasını qaytarırıq
            return cashTransactionRepository.findAllByStoreId(currentUser.getStore().getId());
        }

        // Admindirsə və filtr göndəribsə
        if (filterStoreId != null) {
            return cashTransactionRepository.findAllByStoreId(filterStoreId);
        }

        // Admindirsə və filtr yoxdursa, hamısını qaytar
        return cashTransactionRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    // 3. Yeni Əməliyyat (Mədaxil / Məxaric) - DTO ilə
    @Transactional
    public CashTransaction createTransaction(TransactionRequest request) {
        User currentUser = securityUtils.getCurrentUser();
        Store targetStore = currentUser.getStore();

        // --- A. MAĞAZA MƏNTİQİ (Admin başqa mağaza seçibsə) ---
        boolean isAdmin = currentUser.getRole() == Role.ADMIN;

        if (isAdmin && request.getStoreId() != null) {
            targetStore = storeRepository.findById(request.getStoreId())
                    .orElseThrow(() -> new RuntimeException("Seçilmiş mağaza tapılmadı!"));
        }

        if (targetStore == null) {
            throw new RuntimeException("Kassa əməliyyatı üçün mağaza təyin edilməyib!");
        }

        // --- B. İSTİFADƏÇİ (SATICI) MƏNTİQİ - ✅ DÜZƏLİŞ EDİLDİ ---
        User assignedUser = currentUser;

        // Əgər rol ADMIN və ya MUDUR-dürsə VƏ frontend-dən satıcı (sellerId) seçilibsə
        if ((currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.MUDUR)
                && request.getSellerId() != null) {

            assignedUser = userRepository.findById(request.getSellerId())
                    .orElseThrow(() -> new RuntimeException("Seçilən işçi tapılmadı"));
        }

        // --- C. MƏBLƏĞİN İŞARƏSİ ---
        BigDecimal finalAmount = request.getAmount().abs();
        if (request.getType() == TransactionType.EXPENSE) {
            finalAmount = finalAmount.negate();
        }

        // --- D. YADDA SAXLA ---
        CashTransaction tx = new CashTransaction();
        tx.setAmount(finalAmount);
        tx.setType(request.getType());
        tx.setDescription(request.getDescription());
        tx.setStore(targetStore);
        tx.setUser(assignedUser); // ✅ İndi artıq seçilən satıcının obyekti mənimsədiləcək

        // Xərc Kateqoriyasını təyin et (Yalnız Expense üçündür)
        if (request.getType() == TransactionType.EXPENSE && request.getExpenseCategory() != null) {
            tx.setExpenseCategory(request.getExpenseCategory());
        }

        // Əgər bu bir borc ödənişidirsə
        if (request.getRelatedCustomerId() != null) {
            tx.setRelatedEntityId(request.getRelatedCustomerId());
        }

        return cashTransactionRepository.save(tx);
    }

    // 3.1 Əməliyyatı Redaktə Et (yalnız əl ilə daxil edilmiş Mədaxil / Məxaric)
    // Satış, alış, qaytarma, borc və transfer yazıları başqa məlumatlarla bağlıdır
    // (satışın ödənişi, şirkət/müştəri borcu və s.), ona görə onlar burada dəyişdirilmir.
    @Transactional
    public CashTransaction updateTransaction(Long id, TransactionRequest request) {
        User currentUser = securityUtils.getCurrentUser();

        CashTransaction tx = cashTransactionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Əməliyyat tapılmadı: " + id));

        boolean isAdmin = currentUser.getRole() == Role.ADMIN;
        if (!isAdmin && currentUser.getRole() != Role.MANAGER) {
            throw new RuntimeException("Səlahiyyətiniz yoxdur! Əməliyyatı yalnız Admin və ya Menecer redaktə edə bilər.");
        }
        if (!isAdmin && (currentUser.getStore() == null || tx.getStore() == null
                || !tx.getStore().getId().equals(currentUser.getStore().getId()))) {
            throw new RuntimeException("Bu əməliyyat sizin filiala aid deyil!");
        }
        if (!isEditable(tx)) {
            throw new RuntimeException("Bu əməliyyat avtomatik yaradılıb (satış, alış, borc və ya transfer) və redaktə edilə bilməz.");
        }

        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) == 0) {
            throw new RuntimeException("Məbləğ düzgün deyil!");
        }

        // Növ (Mədaxil / Məxaric) və mağaza dəyişmir, işarə növə görə təyin olunur
        BigDecimal amount = request.getAmount().abs();
        tx.setAmount(tx.getType() == TransactionType.EXPENSE ? amount.negate() : amount);
        tx.setDescription(request.getDescription());

        if (tx.getType() == TransactionType.EXPENSE) {
            tx.setExpenseCategory(request.getExpenseCategory());
        }

        // İşçi seçilibsə dəyiş (seçilməyibsə köhnə işçi qalır)
        if (request.getSellerId() != null) {
            User seller = userRepository.findById(request.getSellerId())
                    .orElseThrow(() -> new RuntimeException("Seçilən işçi tapılmadı"));
            if (!isAdmin && (seller.getStore() == null || !seller.getStore().getId().equals(tx.getStore().getId()))) {
                throw new RuntimeException("Seçilən işçi bu filiala aid deyil!");
            }
            tx.setUser(seller);
        }

        return cashTransactionRepository.save(tx);
    }

    /** Yalnız əl ilə daxil edilmiş, başqa məlumata bağlı olmayan Mədaxil / Məxaric redaktə edilə bilər. */
    public static boolean isEditable(CashTransaction tx) {
        boolean manualType = tx.getType() == TransactionType.INCOME || tx.getType() == TransactionType.EXPENSE;
        boolean linked = tx.getRelatedEntityId() != null; // alış, şirkət və ya müştəri ödənişi
        boolean storePayment = tx.getDescription() != null && tx.getDescription().startsWith("Mağaza ödənişi");
        return manualType && !linked && !storePayment;
    }

    // 4. Sistem daxili istifadə üçün (Overloading)
    public CashTransaction createTransaction(CashTransaction transaction) {
        return cashTransactionRepository.save(transaction);
    }

    // 5. Əməliyyatı Silmək
    @Transactional
    public void deleteTransaction(Long id) {
        if (cashTransactionRepository.existsById(id)) {
            cashTransactionRepository.deleteById(id);
        } else {
            throw new RuntimeException("Əməliyyat tapılmadı: " + id);
        }
    }
}