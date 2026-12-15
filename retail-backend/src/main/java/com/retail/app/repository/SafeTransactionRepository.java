package com.retail.app.repository;

import com.retail.app.model.SafeTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface SafeTransactionRepository extends JpaRepository<SafeTransaction, Long> {

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM SafeTransaction t WHERE t.store.id = :storeId")
    BigDecimal calculateBalanceByStore(@Param("storeId") Long storeId);

    List<SafeTransaction> findAllByStoreIdOrderByDateDescIdDesc(Long storeId);

    List<SafeTransaction> findAllByOrderByDateDescIdDesc();

    List<SafeTransaction> findAllByCompanyId(Long companyId);
}
