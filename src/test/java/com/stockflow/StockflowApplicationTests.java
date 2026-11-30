package com.stockflow;

import com.stockflow.dto.*;
import com.stockflow.exception.SalesOrderException;
import com.stockflow.model.*;
import com.stockflow.service.*;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "STOCKFLOW_RUN_INTEGRATION_TESTS", matches = "true")
class StockflowApplicationTests {
    // Deliberately cannot point to the normal StockFlow database through STOCKFLOW_DB_URL.
    private static final String TEST_URL = "jdbc:postgresql://localhost:5432/stockflow_test";

    @DynamicPropertySource
    static void testProperties(DynamicPropertyRegistry registry) {
        String password = System.getenv("STOCKFLOW_TEST_DB_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("Set STOCKFLOW_TEST_DB_PASSWORD before running integration tests");
        }
        registry.add("spring.datasource.url", () -> TEST_URL);
        registry.add("spring.datasource.username", () -> "stockflow_user");
        registry.add("spring.datasource.password", () -> password);
        registry.add("spring.flyway.url", () -> TEST_URL);
        registry.add("spring.flyway.user", () -> "stockflow_user");
        registry.add("spring.flyway.password", () -> password);
        registry.add("spring.flyway.clean-disabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("stockflow.docs.enabled", () -> true);
        // Test-only credentials; never use these for a deployed application.
        registry.add("stockflow.jwt.secret", () -> java.util.Base64.getEncoder().encodeToString(new byte[32]));
        registry.add("stockflow.admin.email", () -> "integration-admin@example.test");
        registry.add("stockflow.admin.password", () -> "IntegrationOnly123!");
    }

    @Autowired ProductService products;
    @Autowired CustomerService customers;
    @Autowired SalesOrderService orders;
    @Autowired StockMovementService movements;
    @Autowired AuthService auth;
    @Autowired ReportService reports;
    @Autowired JdbcTemplate jdbc;
    @LocalServerPort int port;

    private String tag() { return UUID.randomUUID().toString().replace("-", ""); }
    private Product product(int quantity) {
        return products.createProduct(new ProductRequest("IT-" + tag(), "Integration product",
                new BigDecimal("10.00"), quantity, null, 2, null, null));
    }
    private Customer customer() {
        return customers.create(new CustomerRequest("Test", "Customer", tag() + "@example.test", null, null, true));
    }
    private AuthDtos.Account account() {
        return auth.register(new AuthDtos.Register("Test", "Customer", tag() + "@example.test",
                "IntegrationOnly123!", null, null));
    }
    private SalesOrderRequest request(Long customerId, Product p, int quantity) {
        return new SalesOrderRequest(customerId, List.of(new SalesOrderRequest.Item(p.getId(), quantity)));
    }
    private long movementCount(Product p, StockMovementType type) {
        return movements.getAll(p.getId(), type, null, null, null, 0, 10).totalElements();
    }
    private int httpStatus(String path, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(java.time.Duration.ofSeconds(10)).GET();
        if (token != null) request.header("Authorization", "Bearer " + token);
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    @Test
    void openApiDescribesEndpointsAndBearerSecurity() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/v3/api-docs"))
                .timeout(java.time.Duration.ofSeconds(15)).GET().build();
        var result = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, result.statusCode());
        var document = new tools.jackson.databind.ObjectMapper().readTree(result.body());
        assertEquals("StockFlow API", document.path("info").path("title").asText());
        assertEquals("bearer", document.path("components").path("securitySchemes").path("bearerAuth").path("scheme").asText());
        assertTrue(document.path("paths").path("/api/orders").path("post").path("security").get(0).has("bearerAuth"));
        assertTrue(document.path("paths").path("/api/products").path("get").path("security").isMissingNode()
                || document.path("paths").path("/api/products").path("get").path("security").isEmpty());
        assertTrue(document.path("paths").path("/api/products").path("post").path("responses").has("201"));
        assertTrue(document.path("paths").path("/api/products/{id}/image").path("post").path("requestBody").path("content").has("multipart/form-data"));
        assertFalse(document.path("paths").has("/api/hello"));
        assertEquals(200, httpStatus("/swagger-ui/index.html", null));
        assertEquals(401, httpStatus("/api/reports/overview", null));
    }

    @Test
    void contextLoadsWithDedicatedDatabase() {
        assertEquals("stockflow_test", jdbc.queryForObject("SELECT current_database()", String.class));
    }

    @Test
    void failedMultiProductOrderRollsBackStockAndAudit() {
        Product first = product(5);
        Product second = product(0);
        Customer c = customer();
        assertTrue(first.getId() < second.getId());
        var request = new SalesOrderRequest(c.getId(), List.of(
                new SalesOrderRequest.Item(first.getId(), 2),
                new SalesOrderRequest.Item(second.getId(), 1)));
        assertEquals(409, assertThrows(SalesOrderException.class, () -> orders.create(request, null, null)).getStatus());
        assertEquals(5, products.getProduct(first.getId()).getQuantity());
        assertEquals(0, movementCount(first, StockMovementType.SALE_RESERVED));
        assertEquals(0, orders.getAll(c.getId(), null, 0, 10).totalElements());
    }

    @Test
    void competingCustomersCannotBothBuyLastUnit() throws Exception {
        Product p = product(1);
        Customer first = customer(), second = customer();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> a = pool.submit(() -> trySale(start, first.getId(), p));
            Future<Integer> b = pool.submit(() -> trySale(start, second.getId(), p));
            start.countDown();
            int x = a.get(20, TimeUnit.SECONDS), y = b.get(20, TimeUnit.SECONDS);
            assertTrue((x == 201 && y == 409) || (x == 409 && y == 201));
            assertEquals(0, products.getProduct(p.getId()).getQuantity());
            assertEquals(1, movementCount(p, StockMovementType.SALE_RESERVED));
        } finally { pool.shutdownNow(); }
    }

    private int trySale(CountDownLatch start, Long customerId, Product p) throws InterruptedException {
        start.await();
        try { orders.create(request(customerId, p, 1), null, null); return 201; }
        catch (SalesOrderException e) { return e.getStatus(); }
    }

    @Test
    void concurrentSameKeyReturnsOneOrderAndCancellationRestoresOnce() throws Exception {
        Product p = product(3);
        AuthDtos.Account a = account();
        String key = UUID.randomUUID().toString();
        var request = request(a.customerId(), p, 2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Long> checkout = () -> {
                start.await();
                return orders.create(request, a.id(), key).id();
            };
            Future<Long> first = pool.submit(checkout), second = pool.submit(checkout);
            start.countDown();
            Long orderId = first.get(20, TimeUnit.SECONDS);
            assertEquals(orderId, second.get(20, TimeUnit.SECONDS));
            assertEquals(1, products.getProduct(p.getId()).getQuantity());
            assertEquals(1, movementCount(p, StockMovementType.SALE_RESERVED));
            orders.updateStatus(orderId, SalesOrderStatus.CANCELLED);
            orders.updateStatus(orderId, SalesOrderStatus.CANCELLED);
            assertEquals(3, products.getProduct(p.getId()).getQuantity());
            assertEquals(1, movementCount(p, StockMovementType.SALE_CANCELLED));
        } finally { pool.shutdownNow(); }
    }

    @Test
    void staleProductVersionAfterSaleCannotOverwriteStock() {
        Product p = product(5);
        Customer c = customer();
        orders.create(request(c.getId(), p, 2), null, null);
        var edit = new ProductRequest(p.getSku(), p.getName(), p.getPrice(), 5,
                null, 2, null, p.getVersion());
        assertEquals(409, assertThrows(SalesOrderException.class,
                () -> products.updateProduct(p.getId(), edit)).getStatus());
        assertEquals(3, products.getProduct(p.getId()).getQuantity());
    }

    @Test
    void httpSecurityRejectsAnonymousAndWrongOwner() throws Exception {
        Product p = product(2);
        AuthDtos.Account a = account(), b = account();
        String tokenA = auth.login(new AuthDtos.Login(a.email(), "IntegrationOnly123!")).accessToken();
        String tokenB = auth.login(new AuthDtos.Login(b.email(), "IntegrationOnly123!")).accessToken();
        Long id = orders.create(request(a.customerId(), p, 1), a.id(), UUID.randomUUID().toString()).id();
        assertEquals(200, httpStatus("/api/products", null));
        assertEquals(401, httpStatus("/api/reports/overview", null));
        assertEquals(403, httpStatus("/api/reports/overview", tokenA));
        assertEquals(200, httpStatus("/api/orders/" + id, tokenA));
        assertEquals(403, httpStatus("/api/orders/" + id, tokenB));
    }

    @Test
    void reportsCountOnlyDeliveredSales() {
        Product p = product(5);
        Customer c = customer();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate from = today.minusDays(1), to = today.plusDays(1);
        BigDecimal before = (BigDecimal) reports.report(from, to).totals().get("delivered_sales");
        var pending = orders.create(request(c.getId(), p, 2), null, null);
        assertEquals(0, before.compareTo((BigDecimal) reports.report(from, to).totals().get("delivered_sales")));
        orders.updateStatus(pending.id(), SalesOrderStatus.CONFIRMED);
        orders.updateStatus(pending.id(), SalesOrderStatus.SHIPPED);
        orders.updateStatus(pending.id(), SalesOrderStatus.DELIVERED);
        BigDecimal after = (BigDecimal) reports.report(from, to).totals().get("delivered_sales");
        assertEquals(0, before.add(new BigDecimal("20.00")).compareTo(after));
    }
}
