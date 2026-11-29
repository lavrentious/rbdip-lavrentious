package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClientException;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrderApiDuringMigrationTest {

    private static final int LOAD_THREADS = 4;
    private static final List<String> CUSTOMER_NAMES = List.of("Ivan Petrov", "Anna Sidorova", "Petr Smirnov");

    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("bookstore_migration_load")
            .withUsername("bookstore")
            .withPassword("bookstore");

    private static final String VERSION_BEFORE_CONTRACT;

    static {
        postgres.start();
        VERSION_BEFORE_CONTRACT = versionBeforeContract();
    }

    @DynamicPropertySource
    static void bootOnExpandedSchema(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.flyway.target", () -> VERSION_BEFORE_CONTRACT);
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicInteger created = new AtomicInteger();
    private final List<String> failures = new CopyOnWriteArrayList<>();

    @Test
    void orderApiKeepsWorkingWhileContractMigrationRuns() throws Exception {
        Long productId = createProduct();
        CountDownLatch warmedUp = new CountDownLatch(LOAD_THREADS);
        ExecutorService pool = Executors.newFixedThreadPool(LOAD_THREADS);
        int createdDuringMigration;
        try {
            for (int i = 0; i < LOAD_THREADS; i++) {
                String customerName = CUSTOMER_NAMES.get(i % CUSTOMER_NAMES.size());
                pool.submit(() -> loadOrderApi(productId, customerName, warmedUp));
            }
            assertThat(warmedUp.await(30, TimeUnit.SECONDS)).isTrue();

            int createdBeforeMigration = created.get();
            flyway().migrate();
            createdDuringMigration = created.get() - createdBeforeMigration;
        } finally {
            running.set(false);
            pool.shutdown();
            pool.awaitTermination(30, TimeUnit.SECONDS);
        }

        assertThat(failures).isEmpty();
        assertThat(createdDuringMigration)
                .as("orders are expected to be created while the contract migration is running")
                .isPositive();
        assertThat(customerColumns()).contains("first_name", "last_name").doesNotContain("full_name");
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM customers WHERE first_name = '' OR last_name = ''", Integer.class))
                .isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM customers", Integer.class))
                .as("concurrent orders for the same customer must not create duplicate customers")
                .isEqualTo(CUSTOMER_NAMES.size());

        ResponseEntity<List> response = restTemplate.getForEntity("/orders", List.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).hasSize(created.get());
    }

    private void loadOrderApi(Long productId, String customerName, CountDownLatch warmedUp) {
        createOrder(productId, customerName);
        warmedUp.countDown();
        while (running.get()) {
            createOrder(productId, customerName);
            listOrders();
        }
    }

    private void createOrder(Long productId, String customerName) {
        CreateOrderRequest request = new CreateOrderRequest(
                customerName, "Moscow, Lenina 1", "+79990000000", "regular", null,
                List.of(new CreateOrderRequest.Item(productId, 1)));
        try {
            ResponseEntity<Map> response = restTemplate.postForEntity("/orders", request, Map.class);
            if (response.getStatusCode() == HttpStatus.CREATED) {
                created.incrementAndGet();
            } else {
                failures.add("POST /orders returned " + response.getStatusCode());
            }
        } catch (RestClientException e) {
            failures.add("POST /orders failed: " + e.getMessage());
        }
    }

    private void listOrders() {
        try {
            ResponseEntity<List> response = restTemplate.getForEntity("/orders", List.class);
            if (response.getStatusCode() != HttpStatus.OK) {
                failures.add("GET /orders returned " + response.getStatusCode());
            }
        } catch (RestClientException e) {
            failures.add("GET /orders failed: " + e.getMessage());
        }
    }

    private Long createProduct() {
        ResponseEntity<Map> response = restTemplate.postForEntity(
                "/products", Map.of("name", "Refactoring", "price", new BigDecimal("40.00")), Map.class);
        return Long.valueOf(response.getBody().get("id").toString());
    }

    private List<String> customerColumns() {
        return jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns"
                        + " WHERE table_schema = 'public' AND table_name = 'customers'",
                String.class);
    }

    private static String versionBeforeContract() {
        MigrationInfo[] migrations = flyway().info().all();
        return migrations[migrations.length - 2].getVersion().getVersion();
    }

    private static Flyway flyway() {
        return Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration")
                .load();
    }
}
