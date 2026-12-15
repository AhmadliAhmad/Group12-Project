package com.retail.app.repository;

import com.retail.app.model.Company;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompanyRepository extends JpaRepository<Company, Long> {
    List<Company> findAllByStoreId(Long storeId);

    // We might need to search by name later
    boolean existsByName(String name);
}