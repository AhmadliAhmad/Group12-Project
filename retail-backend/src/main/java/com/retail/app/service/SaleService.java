package com.retail.app.service;

import com.retail.app.dto.*;
import com.retail.app.model.*;
import com.retail.app.model.enums.*;
import com.retail.app.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SaleService {

    private final SaleHeaderRepository saleHeaderRepository;
    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final CashTransactionRepository cashTransactionRepository;
    private final SecurityUtils securityUtils;

    // --- 1. SİYAHI (Tarixçəni Hamı görə bilər - Roluna uyğun) ---
    public List<SaleHeader> getAllSales(Long filterStoreId) {
        User currentUser = securityUtils.getCurrentUser();

        // Admin və ya Baş Ofis hər şeyi görür, digərləri yalnız öz mağazasını
        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getRole() == Role.ADMIN;

        if (!isHeadOfficeOrAdmin) {
            return saleHeaderRepository.findAllByStoreId(currentUser.getStore().getId());
        }

        if (filterStoreId != null) {
            return saleHeaderRepository.findAllByStoreId(filterStoreId);
        }

        return saleHeaderRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    // --- 2. ÇEK AXTRISI (AĞILLI AXTARIŞ) ---
    public SaleHeader getSaleByCode(String code) {
        User currentUser = securityUtils.getCurrentUser();

        if (code == null || code.trim().isEmpty()) {
            throw new RuntimeException("Zəhmət olmasa çek kodunu daxil edin!");
        }

        String cleanCode = code.trim();
        Optional<SaleHeader> saleOpt = saleHeaderRepository.findByReceiptCodeIgnoreCase(cleanCode);

        if (saleOpt.isEmpty() && !cleanCode.toUpperCase().startsWith("S-")) {
            saleOpt = saleHeaderRepository.findByReceiptCodeIgnoreCase("S-" + cleanCode);
        }

        SaleHeader sale = saleOpt.orElseThrow(() -> new RuntimeException("Çek tapılmadı: " + cleanCode));

        boolean isHeadOfficeOrAdmin = currentUser.getStore() == null || currentUser.getRole() == Role.ADMIN;
        if (!isHeadOfficeOrAdmin && !sale.getStore().getId().equals(currentUser.getStore().getId())) {
            throw new RuntimeException("Bu çek sizin mağazaya aid deyil!");
        }
        return sale;
    }

    // --- 3. YENİ SATIŞ (YALNIZ SATICI) ---
    @Transactional
    public SaleHeader processSale(SaleRequest request) {
        User currentUser = securityUtils.getCurrentUser();

        // ✅ TƏHLÜKƏSİZLİK: Yalnız SELLER (Satıcı) satış edə bilər
        if (currentUser.getRole() != Role.SELLER) {
            throw new RuntimeException("İcazə yoxdur: Satış əməliyyatını yalnız SATICI (SELLER) icra edə bilər!");
        }

        Store currentStore = currentUser.getStore();
        if (currentStore == null) {
            throw new RuntimeException("Satış etmək üçün bir mağazaya təhkim olunmalısınız!");
        }

        Customer customer = null;
        if (request.getCustomerId() != null) {
            customer = customerRepository.findById(request.getCustomerId())
                    .orElseThrow(() -> new RuntimeException("Müştəri tapılmadı"));
        }

        SaleHeader saleHeader = new SaleHeader();
        saleHeader.setCustomer(customer);
        saleHeader.setStatus(request.getStatus());
        saleHeader.setPaymentType(request.getPaymentType());
        saleHeader.setReceiptCode("S-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        saleHeader.setStore(currentStore);
        saleHeader.setDescription(request.getDescription());
        saleHeader.setUser(currentUser);

        BigDecimal totalSaleAmount = BigDecimal.ZERO;
        List<SaleDetail> saleDetails = new ArrayList<>();

        for (SaleItemRequest itemRequest : request.getItems()) {
            Product product = productRepository.findById(itemRequest.getProductId())
                    .orElseThrow(() -> new RuntimeException("Məhsul tapılmadı ID: " + itemRequest.getProductId()));

            if (!product.getStore().getId().equals(currentStore.getId())) {
                throw new RuntimeException("Səhv Məhsul! '" + product.getName() + "' sizin mağazada deyil.");
            }

            BigDecimal currentBuyPrice = product.getLastBuyPrice() != null ? product.getLastBuyPrice() : BigDecimal.ZERO;

            // STOK MƏNTİQİ
            if (request.getStatus() == SaleStatus.RESERVED) {
                int currentReserved = product.getReservedQuantity() != null ? product.getReservedQuantity() : 0;
                product.setReservedQuantity(currentReserved + itemRequest.getQuantity());
            } else {
                if (product.getStockQuantity() < itemRequest.getQuantity()) {
                    throw new RuntimeException("Anbarda kifayət qədər mal yoxdur! (Mövcud: " + product.getStockQuantity() + ")");
                }
                product.setStockQuantity(product.getStockQuantity() - itemRequest.getQuantity());
            }
            productRepository.save(product);

            SaleDetail detail = new SaleDetail();
            detail.setProduct(product);
            detail.setQuantity(itemRequest.getQuantity());
            detail.setSellPrice(itemRequest.getManualPrice());
            detail.setOriginalBuyPrice(currentBuyPrice);
            detail.setSaleHeader(saleHeader);

            saleDetails.add(detail);
            totalSaleAmount = totalSaleAmount.add(itemRequest.getManualPrice().multiply(new BigDecimal(itemRequest.getQuantity())));
        }

        saleHeader.setDetails(saleDetails);
        saleHeader.setTotalAmount(totalSaleAmount);

        // --- ÖDƏNİŞ MƏNTİQİ ---
        if (request.getStatus() == SaleStatus.COMPLETED && request.getPaymentType() == PaymentType.CASH) {
            saleHeader.setPaidAmount(totalSaleAmount);
            saleHeader = saleHeaderRepository.save(saleHeader);

            createTransaction(saleHeader, totalSaleAmount, TransactionType.SALE_CASH, "Nəğd Satış", currentStore, currentUser);
        }
        else if (request.getStatus() == SaleStatus.COMPLETED && request.getPaymentType() == PaymentType.CREDIT) {
            BigDecimal paid = request.getPaidAmount() != null ? request.getPaidAmount() : BigDecimal.ZERO;
            saleHeader.setPaidAmount(paid);
            saleHeader = saleHeaderRepository.save(saleHeader);

            if (paid.compareTo(BigDecimal.ZERO) > 0) {
                createTransaction(saleHeader, paid, TransactionType.SALE_CASH, "Nisyə Satış (İlkin Ödəniş)", currentStore, currentUser);
            }

            BigDecimal remainingDebt = totalSaleAmount.subtract(paid);
            if (remainingDebt.compareTo(BigDecimal.ZERO) > 0) {
                createTransaction(saleHeader, remainingDebt, TransactionType.SALE_CREDIT, "Nisyə Borc", currentStore, currentUser);
            }
        }
        else if (request.getStatus() == SaleStatus.RESERVED) {
            BigDecimal deposit = request.getPaidAmount() != null ? request.getPaidAmount() : BigDecimal.ZERO;
            saleHeader.setPaidAmount(deposit);
            saleHeader = saleHeaderRepository.save(saleHeader);

            if (deposit.compareTo(BigDecimal.ZERO) > 0) {
                createTransaction(saleHeader, deposit, TransactionType.BEH_IN, "Beh", currentStore, currentUser);
            }
        } else {
            saleHeader = saleHeaderRepository.save(saleHeader);
        }

        return saleHeader;
    }

    // --- 4. BEHİ TAMAMLAMAQ (YALNIZ SATICI) ---
    @Transactional
    public SaleHeader completeReservation(CompleteReservationRequest request) {
        User currentUser = securityUtils.getCurrentUser();

        // ✅ TƏHLÜKƏSİZLİK: Behi tamamlamaq da satışdır, yalnız SELLER edə bilər
        if (currentUser.getRole() != Role.SELLER) {
            throw new RuntimeException("İcazə yoxdur: Satışı tamamlamaq yalnız SATICI səlahiyyətindədir!");
        }

        SaleHeader saleHeader = getSaleByCode(getSaleByIdForCheck(request.getSaleId()).getReceiptCode());

        if (saleHeader.getStatus() != SaleStatus.RESERVED) {
            throw new RuntimeException("Bu satış rezervasiya deyil!");
        }

        for (SaleDetail detail : saleHeader.getDetails()) {
            Product product = detail.getProduct();
            if (product.getStockQuantity() < detail.getQuantity()) {
                throw new RuntimeException("Stokda mal yoxdur: " + product.getName());
            }

            int currentReserved = product.getReservedQuantity() != null ? product.getReservedQuantity() : 0;
            product.setReservedQuantity(Math.max(0, currentReserved - detail.getQuantity()));

            product.setStockQuantity(product.getStockQuantity() - detail.getQuantity());
            productRepository.save(product);
        }

        BigDecimal total = saleHeader.getTotalAmount();
        BigDecimal remaining = total.subtract(saleHeader.getPaidAmount());

        saleHeader.setStatus(SaleStatus.COMPLETED);
        saleHeader.setPaymentType(request.getPaymentType());
        saleHeader.setPaidAmount(total);
        saleHeader = saleHeaderRepository.save(saleHeader);

        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            TransactionType type = (request.getPaymentType() == PaymentType.CASH) ? TransactionType.SALE_CASH : TransactionType.SALE_CREDIT;
            createTransaction(saleHeader, remaining, type, "Beh Tamamlandı", saleHeader.getStore(), currentUser);
        }
        return saleHeader;
    }

    // --- 5. QAYTARMA (REFUND) ---
    @Transactional
    public SaleHeader processReturn(ReturnRequest request) {
        User currentUser = securityUtils.getCurrentUser();
        Store currentStore = currentUser.getStore();

        // Qaytarma əməliyyatını adətən Müdürlər də edə bilir, ona görə bura məhdudiyyət qoymadım.
        // Əgər yalnız Satıcı olsun istəsəniz, bura da eyni if şərtini əlavə edə bilərsiniz.

        SaleHeader originalSale = getSaleByCode(request.getOriginalReceiptCode());

        if (currentStore != null && !originalSale.getStore().getId().equals(currentStore.getId())) {
            throw new RuntimeException("Bu çek başqa mağazaya aiddir, qaytarma edilə bilməz!");
        }

        SaleHeader returnHeader = new SaleHeader();
        returnHeader.setStatus(SaleStatus.RETURNED);
        returnHeader.setPaymentType(request.getPaymentType());
        returnHeader.setReceiptCode("R-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        returnHeader.setStore(originalSale.getStore());
        returnHeader.setUser(currentUser);

        BigDecimal totalRefundAmount = BigDecimal.ZERO;
        List<SaleDetail> returnDetails = new ArrayList<>();

        for (ReturnItemRequest item : request.getItems()) {
            Product product = productRepository.findById(item.getProductId())
                    .orElseThrow(() -> new RuntimeException("Məhsul tapılmadı"));

            product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
            productRepository.save(product);

            SaleDetail detail = new SaleDetail();
            detail.setProduct(product);
            detail.setQuantity(item.getQuantity());
            detail.setSellPrice(item.getPrice());
            detail.setOriginalBuyPrice(product.getLastBuyPrice());
            detail.setSaleHeader(returnHeader);

            returnDetails.add(detail);
            totalRefundAmount = totalRefundAmount.add(item.getPrice().multiply(new BigDecimal(item.getQuantity())));
        }

        returnHeader.setDetails(returnDetails);
        returnHeader.setTotalAmount(totalRefundAmount);
        returnHeader.setPaidAmount(totalRefundAmount);
        returnHeader = saleHeaderRepository.save(returnHeader);

        // KASSA (QAYTARMA)
        CashTransaction refundTx = new CashTransaction();
        refundTx.setRelatedEntityId(returnHeader.getId());
        refundTx.setStore(returnHeader.getStore());
        refundTx.setAmount(totalRefundAmount.negate());
        refundTx.setUser(currentUser);

        if (request.getPaymentType() == PaymentType.CASH) {
            refundTx.setType(TransactionType.REFUND_CASH);
            refundTx.setDescription("Qaytarma (" + originalSale.getReceiptCode() + ") -> " + returnHeader.getReceiptCode());
            cashTransactionRepository.save(refundTx);
        }
        else if (request.getPaymentType() == PaymentType.CREDIT) {
            refundTx.setType(TransactionType.REFUND_CREDIT);
            refundTx.setDescription("Nisyə Qaytarma: " + originalSale.getReceiptCode());
            cashTransactionRepository.save(refundTx);

            if(originalSale.getCustomer() != null) {
                Customer c = originalSale.getCustomer();
                c.setCurrentDebt(c.getCurrentDebt().subtract(totalRefundAmount));
                customerRepository.save(c);
            }
        }
        return returnHeader;
    }

    // --- 6. LƏĞV ET (CANCEL) ---
    @Transactional
    public void cancelSale(Long saleId) {
        SaleHeader saleHeader = getSaleByIdForCheck(saleId);
        User currentUser = securityUtils.getCurrentUser();

        // Müdür və ya Admin ləğv edə bilər, amma mağaza uyğun olmalıdır
        if (currentUser.getStore() != null && !saleHeader.getStore().getId().equals(currentUser.getStore().getId())) {
            throw new RuntimeException("Səlahiyyətiniz yoxdur!");
        }

        if (saleHeader.getStatus() == SaleStatus.RETURNED) {
            throw new RuntimeException("Artıq qaytarılıb!");
        }

        for (SaleDetail detail : saleHeader.getDetails()) {
            Product product = detail.getProduct();
            if (saleHeader.getStatus() == SaleStatus.RESERVED) {
                int currentReserved = product.getReservedQuantity() != null ? product.getReservedQuantity() : 0;
                product.setReservedQuantity(Math.max(0, currentReserved - detail.getQuantity()));
            } else {
                product.setStockQuantity(product.getStockQuantity() + detail.getQuantity());
            }
            productRepository.save(product);
        }

        BigDecimal amountToRefund = saleHeader.getPaidAmount();
        if (amountToRefund != null && amountToRefund.compareTo(BigDecimal.ZERO) > 0) {
            TransactionType type = (saleHeader.getPaymentType() == PaymentType.CASH) ? TransactionType.REFUND_CASH : TransactionType.REFUND_CREDIT;
            createTransaction(saleHeader, amountToRefund.negate(), type, "Ləğv", saleHeader.getStore(), currentUser);
        }

        saleHeader.setStatus(SaleStatus.RETURNED);
        saleHeaderRepository.save(saleHeader);
    }

    // --- 7. SİL (DELETE) ---
    @Transactional
    public void deleteSale(Long id) {
        // Silmə əməliyyatını adətən yalnız Admin etməlidir, amma burada mövcud məntiqi saxladım.
        if (saleHeaderRepository.existsById(id)) {
            saleHeaderRepository.deleteById(id);
        } else {
            throw new RuntimeException("Satış tapılmadı");
        }
    }

    // --- KÖMƏKÇİ METODLAR ---
    private void createTransaction(SaleHeader sale, BigDecimal amount, TransactionType type, String desc, Store store, User user) {
        CashTransaction t = new CashTransaction();
        t.setRelatedEntityId(sale.getId());
        t.setAmount(amount);
        t.setType(type);
        t.setStore(store);
        t.setUser(user);

        if (type == TransactionType.SALE_CREDIT || type == TransactionType.REFUND_CREDIT) {
            Customer c = sale.getCustomer();
            if (c != null) {
                c.setCurrentDebt(c.getCurrentDebt().add(amount));
                customerRepository.save(c);
            }
            t.setDescription(desc + ": " + (c != null ? c.getFullName() : ""));
        } else {
            t.setDescription(desc + " (" + sale.getReceiptCode() + ")");
        }
        cashTransactionRepository.save(t);
    }

    private SaleHeader getSaleByIdForCheck(Long id) {
        return saleHeaderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Satış tapılmadı"));
    }
}