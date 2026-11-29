package com.rbdip.bookstore.order;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByFirstNameAndLastName(String firstName, String lastName);

    @Modifying
    @Query(value = "INSERT INTO customers (first_name, last_name, address, phone)"
            + " VALUES (:firstName, :lastName, :address, :phone)"
            + " ON CONFLICT (first_name, last_name) DO NOTHING", nativeQuery = true)
    void insertIfAbsent(String firstName, String lastName, String address, String phone);
}
