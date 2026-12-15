package com.retail.app.repository;
import com.retail.app.model.PurchaseHeader;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PurchaseHeaderRepository extends JpaRepository<PurchaseHeader, Long> {
    List<PurchaseHeader> findAllByStoreId(Long storeId, Sort sort);
}