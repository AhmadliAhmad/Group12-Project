package com.retail.app.service;

import com.retail.app.dto.PurchaseHeaderDTO; // DTO import edildi
import com.retail.app.dto.PurchaseItemRequest;
import com.retail.app.dto.PurchaseRequest;
import com.retail.app.mapper.PurchaseMapper; // Mapper import edildi
import com.retail.app.model.*;
import com.retail.app.model.enums.PaymentType;
import com.retail.app.model.enums.Role;
import com.retail.app.model.enums.TransactionType;
import com.retail.app.repository.ProductRepository;
import com.retail.app.repository.PurchaseHeaderRepository;
import com.retail.app.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PurchaseService {

    private final PurchaseHeaderRepository purchaseHeaderRepository;
    private final ProductRepository productRepository;
    private final CompanyService companyService;
    private final FinanceService financeService;
    private final SecurityUtils securityUtils;
    private final UserRepository userRepository;
    private final ProductService productService;
    private final PurchaseMapper purchaseMapper; // ✅ MAPPER ƏLAVƏ OLUNDU

    // --- 1. TARİXÇƏ ÜÇÜN METOD (DTO Qaytarır) ---
    @Transactional(readOnly = true) // Lazy loading xətasının qarşısını alır
    public List<PurchaseHeaderDTO> getAllPurchases() {
        User currentUser = securityUtils.getCurrentUser();
        List<PurchaseHeader> headers;

        // Mağaza filtrasiyası
        if (currentUser.getStore() != null && currentUser.getRole() != Role.ADMIN) {
            headers = purchaseHeaderRepository.findAllByStoreId(
                    currentUser.getStore().getId(),
                    Sort.by(Sort.Direction.DESC, "id")
            );
        } else {
            headers = purchaseHeaderRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
        }

        // ✅ Entity -> DTO Çevrilməsi
        return headers.stream()
                .map(purchaseMapper::toHeaderDTO)
                .collect(Collectors.toList());
    }

    // --- 2. YENİ ALIŞ YARATMAQ ---
    @Transactional
    public PurchaseHeaderDTO createPurchase(PurchaseRequest request) { // Return type DTO oldu
        User currentUser = securityUtils.getCurrentUser();
        Store currentStore = currentUser.getStore();

        if (currentStore == null) {
            throw new RuntimeException("Mal alışı etmək üçün bir mağazada olmalısınız!");
        }

        User assignedUser = currentUser;

        if ((currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.MANAGER)
            && request.getSellerId() != null) {
            User selectedSeller = userRepository.findById(request.getSellerId())
                    .orElseThrow(() -> new RuntimeException("Seçilən satıcı tapılmadı!"));
            if (selectedSeller.getStore() != null && !selectedSeller.getStore().getId().equals(currentStore.getId())) {
                throw new RuntimeException("Bu satıcı sizin mağazada deyil!");
            }
            assignedUser = selectedSeller;
        }

        PurchaseHeader purchaseHeader = new PurchaseHeader();
        purchaseHeader.setSupplierCompany(companyService.getCompanyById(request.getCompanyId()));
        purchaseHeader.setPaymentType(request.getPaymentType());
        purchaseHeader.setReceiptCode("P-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        purchaseHeader.setStore(currentStore);
        purchaseHeader.setUser(assignedUser);

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<PurchaseDetail> details = new ArrayList<>();

        for (PurchaseItemRequest item : request.getItems()) {
            Product product = productRepository.findById(item.getProductId())
                    .orElseThrow(() -> new RuntimeException("Məhsul tapılmadı ID: " + item.getProductId()));

            if (!product.getStore().getId().equals(currentStore.getId())) {
                throw new RuntimeException("Məhsul sizin mağazada deyil: " + product.getName());
            }

            if (item.getPurchasePrice() == null) {
                throw new RuntimeException("Xəta: '" + product.getName() + "' məhsulunun alış qiyməti boş ola bilməz!");
            }

            if (item.getSalePrice() != null) {
                product.setSalePrice(item.getSalePrice());
                productRepository.save(product);
            }

            productService.addSupply(product.getId(), item.getPurchasePrice(), item.getQuantity());

            PurchaseDetail detail = new PurchaseDetail();
            detail.setProduct(product);
            detail.setQuantity(item.getQuantity());
            detail.setPurchasePrice(item.getPurchasePrice());
            detail.setPurchaseHeader(purchaseHeader);

            details.add(detail);

            BigDecimal lineTotal = item.getPurchasePrice().multiply(new BigDecimal(item.getQuantity()));
            totalAmount = totalAmount.add(lineTotal);
        }

        purchaseHeader.setDetails(details);
        purchaseHeader.setTotalAmount(totalAmount);
        purchaseHeader = purchaseHeaderRepository.save(purchaseHeader);

        if (request.getPaymentType() == PaymentType.CREDIT) {
            companyService.increaseDebt(request.getCompanyId(), totalAmount);
        } else if (request.getPaymentType() == PaymentType.CASH) {
            CashTransaction tx = new CashTransaction();
            tx.setAmount(totalAmount.negate());
            tx.setType(TransactionType.EXPENSE);
            tx.setDescription("Mal Alışı: " + purchaseHeader.getReceiptCode() + " (" + purchaseHeader.getSupplierCompany().getName() + ")");
            tx.setRelatedEntityId(purchaseHeader.getId());
            tx.setStore(currentStore);
            tx.setUser(assignedUser);
            financeService.createTransaction(tx);
        }

        // ✅ Return DTO
        return purchaseMapper.toHeaderDTO(purchaseHeader);
    }
}