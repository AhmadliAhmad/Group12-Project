package com.retail.app.repository;

import com.retail.app.model.PurchaseDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PurchaseDetailRepository extends JpaRepository<PurchaseDetail, Long> {

    // Məhsul ID-sinə görə alış detallarını gətir
    List<PurchaseDetail> findAllByProductId(Long productId);
}