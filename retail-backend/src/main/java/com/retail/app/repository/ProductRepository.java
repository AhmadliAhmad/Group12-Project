package com.retail.app.repository;

import com.retail.app.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    // 1. Filiala görə məhsullar
    List<Product> findAllByStoreId(Long storeId);

    // 2. Yaratmaq üçün yoxlama
    boolean existsByNameAndStoreId(String name, Long storeId);

    // 3. Barkod və Mağaza (Satış üçün)
    Optional<Product> findByBarcodeAndStoreId(String barcode, Long storeId);

    // ✅ 4. AD VƏ MAĞAZA (Bunu Edit üçün istifadə edəcəyik)
    Optional<Product> findByNameAndStoreId(String name, Long storeId);

    // (findByBarcode metodunu sildim, çünki artıq ada görə yoxlayırıq)
}