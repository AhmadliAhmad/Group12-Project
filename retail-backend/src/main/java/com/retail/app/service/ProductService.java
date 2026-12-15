package com.retail.app.service;

import com.retail.app.dto.ProductHistoryDTO;
import com.retail.app.dto.ProductRequest;
import com.retail.app.model.Product;
import com.retail.app.model.Store;
import com.retail.app.model.User;
import com.retail.app.repository.ProductRepository;
import com.retail.app.repository.PurchaseDetailRepository;
import com.retail.app.repository.SaleDetailRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final SaleDetailRepository saleDetailRepository;
    private final PurchaseDetailRepository purchaseDetailRepository;
    private final SecurityUtils securityUtils;

    // 1. Bütün məhsulları gətir
    public List<Product> getAllProducts(Long filterStoreId) {
        User currentUser = securityUtils.getCurrentUser();
        if (currentUser.getStore() != null && !currentUser.getStore().getId().equals(1L)) {
            return productRepository.findAllByStoreId(currentUser.getStore().getId());
        }
        if (filterStoreId != null) {
            return productRepository.findAllByStoreId(filterStoreId);
        }
        return productRepository.findAll();
    }

    // 2. Yeni məhsul yarat
    @Transactional
    public Product createProduct(ProductRequest request) {
        User currentUser = securityUtils.getCurrentUser();
        Store currentStore = currentUser.getStore();

        if (currentStore == null) {
            throw new RuntimeException("Siz heç bir mağazaya təhkim olunmamısınız!");
        }

        if (productRepository.existsByNameAndStoreId(request.getName(), currentStore.getId())) {
            throw new RuntimeException("Bu adda məhsul artıq mövcuddur: " + request.getName());
        }

        Product product = new Product();
        product.setName(request.getName());
        product.setBarcode(request.getBarcode());
        product.setPurchasePrice(request.getPurchasePrice());
        product.setSalePrice(request.getSalePrice());
        product.setStockQuantity(request.getStockQuantity() != null ? request.getStockQuantity() : 0);
        product.setStore(currentStore);

        return productRepository.save(product);
    }

    // ✅ 3. MƏHSULU TAM YENİLƏ (EDIT) - ADA GÖRƏ YOXLAMA
    @Transactional
    public Product updateProduct(Long id, Product productDetails) {
        // 1. Məhsulu tapırıq
        Product currentProduct = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Məhsul tapılmadı ID: " + id));

        // 2. ADIN UNİKALLIĞINI YOXLAYIRIQ (Barkod əvəzinə)
        // Əgər ad dəyişibsə və ya eyni qalıbsa, bu adın həmin filialda başqa məhsulda olub-olmadığını yoxlayırıq
        if (productDetails.getName() != null && !productDetails.getName().trim().isEmpty()) {

            // Cari məhsulun olduğu mağaza ID-sini götürürük
            Long storeId = currentProduct.getStore().getId();

            // Bazada bu adda və bu mağazada məhsul varmı?
            productRepository.findByNameAndStoreId(productDetails.getName(), storeId)
                    .ifPresent(existingProduct -> {
                        // Tapılan məhsulun ID-si bizimkindən fərqlidirsə, deməli başqa məhsulun adını götürmək istəyirik -> XƏTA
                        if (!existingProduct.getId().equals(id)) {
                            throw new RuntimeException("Bu adda məhsul bu filialda artıq mövcuddur: " + productDetails.getName());
                        }
                    });
        }

        // 3. Məlumatları yeniləyirik
        currentProduct.setName(productDetails.getName());

        // Barkodu yoxlamadan birbaşa yazırıq (boş ola bilər, təkrar ola bilər)
        currentProduct.setBarcode(productDetails.getBarcode());

        if (productDetails.getPurchasePrice() != null) {
            currentProduct.setPurchasePrice(productDetails.getPurchasePrice());
        }

        // Stok miqdarını da yenilə (Admin əl ilə dəyişibsə)
        if (productDetails.getStockQuantity() != null) {
            currentProduct.setStockQuantity(productDetails.getStockQuantity());
        }

        // 4. Yadda saxlayırıq
        return productRepository.save(currentProduct);
    }

    // 4. Stoku yenilə (Sadəcə say dəyişəndə - Məsələn, inventarizasiya)
    @Transactional
    public Product updateStock(Long id, int quantityChange) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Məhsul tapılmadı ID: " + id));

        int newStock = product.getStockQuantity() + quantityChange;
        if (newStock < 0) {
            throw new RuntimeException("Stok mənfi ola bilməz!");
        }

        product.setStockQuantity(newStock);
        return productRepository.save(product);
    }

    // 4.1 MƏDAXİL ZAMANI (Qiymət Ortalaması ilə)
    @Transactional
    public void addSupply(Long productId, BigDecimal newSupplyPrice, int newSupplyQuantity) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Məhsul tapılmadı ID: " + productId));

        updateProductPriceToAverage(product, newSupplyPrice, newSupplyQuantity);
        product.setStockQuantity(product.getStockQuantity() + newSupplyQuantity);
        productRepository.save(product);
    }

    private void updateProductPriceToAverage(Product product, BigDecimal newSupplyPrice, int newSupplyQuantity) {
        if (product.getStockQuantity() == null || product.getStockQuantity() <= 0 || product.getPurchasePrice() == null) {
            product.setPurchasePrice(newSupplyPrice);
            return;
        }
        BigDecimal currentTotalValue = product.getPurchasePrice().multiply(new BigDecimal(product.getStockQuantity()));
        BigDecimal newSupplyTotalValue = newSupplyPrice.multiply(new BigDecimal(newSupplyQuantity));
        BigDecimal totalValue = currentTotalValue.add(newSupplyTotalValue);
        int totalQuantity = product.getStockQuantity() + newSupplyQuantity;
        BigDecimal newAveragePrice = totalValue.divide(new BigDecimal(totalQuantity), 2, RoundingMode.HALF_UP);
        product.setPurchasePrice(newAveragePrice);
    }

    // 5. Silmək
    @Transactional
    public void deleteProduct(Long id) {
        productRepository.deleteById(id);
    }

    // --- 6. MƏHSUL TARİXÇƏSİ ---
    public List<ProductHistoryDTO> getProductHistory(Long productId) {
        List<ProductHistoryDTO> history = new ArrayList<>();

        var sales = saleDetailRepository.findAllByProductId(productId);
        for (var item : sales) {
            ProductHistoryDTO dto = new ProductHistoryDTO();
            dto.setId(item.getId());
            if (item.getSaleHeader() != null) {
                dto.setDate(item.getSaleHeader().getDate());
                if (item.getSaleHeader().getCustomer() != null) {
                    dto.setRelatedParty(item.getSaleHeader().getCustomer().getFullName());
                } else {
                    dto.setRelatedParty("Ümumi Müştəri");
                }
                if (item.getSaleHeader().getUser() != null) {
                    dto.setOperator(item.getSaleHeader().getUser().getUsername());
                } else {
                    dto.setOperator("Naməlum");
                }
            }
            dto.setType("SALE");
            dto.setQuantity(item.getQuantity());
            dto.setPrice(item.getSellPrice());
            history.add(dto);
        }

        var purchases = purchaseDetailRepository.findAllByProductId(productId);
        for (var item : purchases) {
            ProductHistoryDTO dto = new ProductHistoryDTO();
            dto.setId(item.getId());
            if (item.getPurchaseHeader() != null) {
                dto.setDate(item.getPurchaseHeader().getPurchaseDate());
                if (item.getPurchaseHeader().getSupplierCompany() != null) {
                    dto.setRelatedParty(item.getPurchaseHeader().getSupplierCompany().getName());
                } else {
                    dto.setRelatedParty("Naməlum Şirkət");
                }
                if (item.getPurchaseHeader().getUser() != null) {
                    dto.setOperator(item.getPurchaseHeader().getUser().getUsername());
                } else {
                    dto.setOperator("Naməlum");
                }
            }
            dto.setType("PURCHASE");
            dto.setQuantity(item.getQuantity());
            dto.setPrice(item.getPurchasePrice());
            history.add(dto);
        }

        return history.stream()
                .sorted(Comparator.comparing(ProductHistoryDTO::getDate, Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .collect(Collectors.toList());
    }
}