package com.rbdip.bookstore.order;

record CustomerName(String firstName, String lastName) {

    static CustomerName fromFullName(String fullName) {
        String[] parts = fullName.trim().split("\\s+", 2);
        return new CustomerName(parts[0], parts.length > 1 ? parts[1] : "");
    }
}
