package com.retail.app.repository;

import com.retail.app.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {
    List<Customer> findAllByStoreId(Long storeId);


    Optional<Customer> findByPhoneNumber(String phoneNumber);

    // Custom query to ignore the @Where clause and see EVERYTHING (including deleted)
    @Query(value = "SELECT * FROM customers", nativeQuery = true)
    List<Customer> findAllIncludingDeleted();

    // Custom query to find a specific deleted user to restore them
    @Query(value = "SELECT * FROM customers WHERE id = ?1", nativeQuery = true)
    Optional<Customer> findByIdRaw(Long id);
}