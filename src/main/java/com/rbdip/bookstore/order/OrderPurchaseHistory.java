package com.rbdip.bookstore.order;

import com.rbdip.bookstore.review.PurchaseHistory;
import org.springframework.stereotype.Service;

@Service
class OrderPurchaseHistory implements PurchaseHistory {

    private final OrderItemRepository orderItemRepository;

    OrderPurchaseHistory(OrderItemRepository orderItemRepository) {
        this.orderItemRepository = orderItemRepository;
    }

    @Override
    public boolean hasPurchase(Long productId, String customerName) {
        if (customerName == null || customerName.isBlank()) {
            return false;
        }
        CustomerName name = CustomerName.fromFullName(customerName);
        return orderItemRepository.existsByProductIdAndOrderCustomerFirstNameAndOrderCustomerLastName(
                productId, name.firstName(), name.lastName());
    }
}
