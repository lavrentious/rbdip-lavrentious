package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CustomerTest {

    @Test
    void splitsFullNameIntoFirstAndLastName() {
        Customer customer = new Customer("Anna Sidorova", "SPb, Nevsky 10", "+79990000000");

        assertThat(customer.getFirstName()).isEqualTo("Anna");
        assertThat(customer.getLastName()).isEqualTo("Sidorova");
        assertThat(customer.getFullName()).isEqualTo("Anna Sidorova");
    }

    @Test
    void keepsRestOfTheNameAsLastName() {
        Customer customer = new Customer("Anna Maria Sidorova", "SPb, Nevsky 10", null);

        assertThat(customer.getFirstName()).isEqualTo("Anna");
        assertThat(customer.getLastName()).isEqualTo("Maria Sidorova");
    }

    @Test
    void singleWordNameLeavesLastNameEmpty() {
        Customer customer = new Customer("Cher", "LA", null);

        assertThat(customer.getFirstName()).isEqualTo("Cher");
        assertThat(customer.getLastName()).isEmpty();
        assertThat(customer.getFullName()).isEqualTo("Cher");
    }
}
