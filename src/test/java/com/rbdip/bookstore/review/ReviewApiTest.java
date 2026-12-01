package com.rbdip.bookstore.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.order.CreateOrderRequest;
import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ReviewApiTest extends AbstractIntegrationTest {

    @Autowired
    private PurchaseHistory purchaseHistory;

    @Test
    void matchesPurchaseByAuthorAndProduct() {
        Long purchasedProductId = createProduct("Refactoring");
        Long otherProductId = createProduct("Clean Code");

        CreateOrderRequest request = new CreateOrderRequest(
                "Test Customer", "Test Address", null, "regular", null,
                List.of(new CreateOrderRequest.Item(purchasedProductId, 1)));
        assertThat(restTemplate.postForEntity("/orders", request, Map.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        assertThat(purchaseHistory.hasPurchase(purchasedProductId, "Test Customer")).isTrue();
        assertThat(purchaseHistory.hasPurchase(purchasedProductId, "Another Customer")).isFalse();
        assertThat(purchaseHistory.hasPurchase(otherProductId, "Test Customer")).isFalse();
    }

    @Test
    void acceptsReviewWithoutPurchase() {
        String path = "/products/" + createProduct("Refactoring") + "/reviews";

        ResponseEntity<Map> created = restTemplate.postForEntity(
                path, Map.of("authorName", "Test Customer", "rating", 4, "comment", "Helpful"), Map.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ResponseEntity<List> reviews = restTemplate.getForEntity(path, List.class);
        assertThat(reviews.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reviews.getBody())
                .containsExactly(Map.of("authorName", "Test Customer", "rating", 4, "comment", "Helpful"));
    }

    private Long createProduct(String name) {
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/products", Map.of("name", name, "price", 40), Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return Long.valueOf(response.getBody().get("id").toString());
    }
}
