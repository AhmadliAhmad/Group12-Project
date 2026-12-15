package com.retail.app.repository;

import com.retail.app.model.SaleDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SaleDetailRepository extends JpaRepository<SaleDetail, Long> {

    // Məhsul ID-sinə görə satış detallarını gətir
    List<SaleDetail> findAllByProductId(Long productId);
}