package com.rbdip.bookstore.order;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    boolean existsByProductIdAndOrderCustomerFirstNameAndOrderCustomerLastName(
            Long productId, String firstName, String lastName);
}
