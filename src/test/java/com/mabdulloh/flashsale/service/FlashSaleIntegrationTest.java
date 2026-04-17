package com.mabdulloh.flashsale.service;

import com.mabdulloh.flashsale.dto.event.OrderEvent;
import com.mabdulloh.flashsale.dto.request.PurchaseRequest;
import com.mabdulloh.flashsale.dto.response.PurchaseResponse;
import com.mabdulloh.flashsale.enums.PurchaseStatus;
import com.mabdulloh.flashsale.repository.OrderRepository;
import lombok.extern.slf4j.Slf4j;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Testcontainers
class FlashSaleIntegrationTest {

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("apache/kafka:3.7.0"));

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("flash_sale_db")
            .withUsername("user")
            .withPassword("password");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", redis::getFirstMappedPort);

        // MANDATORY for the Consumer to work in tests
        registry.add("spring.kafka.consumer.auto-offset-reset", () -> "earliest");
        registry.add("spring.kafka.consumer.properties.spring.json.trusted.packages", () -> "*");
    }

    @Autowired
    private FlashSaleService flashSaleService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private OrderRepository orderRepository;

    /* CRITICAL: REMOVED @MockitoBean private KafkaTemplate kafkaTemplate;
       By removing the mock, we use the REAL KafkaTemplate from your KafkaConfig.
    */

    @BeforeEach
    void cleanUp() {
        // Clear Redis and DB between tests to ensure isolation
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
        orderRepository.deleteAll();
    }

    @Test
    @DisplayName("Real Redis Lua Script: Should decrement stock and prevent double-buy")
    void testRealLuaScriptLogic() {
        Long productId = 99L;
        String userId = "tester-1";
        String stockKey = "product:stock:" + productId;

        redisTemplate.opsForValue().set(stockKey, "10");

        PurchaseRequest firstRequest = new PurchaseRequest(productId, userId);
        PurchaseResponse firstResponse = flashSaleService.processPurchase(firstRequest);

        assertEquals(PurchaseStatus.SUCCESS, firstResponse.status());
        assertEquals("9", redisTemplate.opsForValue().get(stockKey));

        PurchaseResponse secondResponse = flashSaleService.processPurchase(firstRequest);
        assertEquals(PurchaseStatus.FAILED, secondResponse.status());
        assertTrue(secondResponse.message().contains("Limit exceeded"));
    }

    @Test
    @DisplayName("Concurrency: 50 threads competing for 10 items")
    void testConcurrentPurchases() throws InterruptedException {
        Long productId = 101L;
        String stockKey = "product:stock:" + productId;
        redisTemplate.opsForValue().set(stockKey, "10");

        int numberOfThreads = 50;
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        CountDownLatch latch = new CountDownLatch(numberOfThreads);
        AtomicInteger successCount = new AtomicInteger();

        for (int i = 0; i < numberOfThreads; i++) {
            String userId = "user-" + i;
            executor.submit(() -> {
                try {
                    PurchaseResponse response = flashSaleService.processPurchase(new PurchaseRequest(productId, userId));
                    if (PurchaseStatus.SUCCESS.equals(response.status())) {
                        successCount.incrementAndGet();
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        assertTrue(latch.await(15, TimeUnit.SECONDS));

        assertEquals(10, successCount.get());
        assertEquals("0", redisTemplate.opsForValue().get(stockKey));
    }

    @Test
    @DisplayName("End-to-End: Purchase should eventually create an 'ORDERED' record in Postgres")
    void testEndToEndPersistence() {
        Long productId = 202L;
        String userId = "e2e-user";
        redisTemplate.opsForValue().set("product:stock:" + productId, "1");

        var response = flashSaleService.processPurchase(new PurchaseRequest(productId, userId));
        assertEquals(PurchaseStatus.SUCCESS, response.status());

        // Awaitility polls the database until the consumer finishes its job
        Awaitility.await()
                .atMost(5, TimeUnit.SECONDS)
                .pollInterval(Duration.ofMillis(500))
                .untilAsserted(() -> {
                    var orders = orderRepository.findAll();
                    boolean exists = orders.stream()
                            .anyMatch(o -> o.getUserId().equals(userId) && o.getProductId().equals(productId));

                    assertTrue(exists, "Consumer failed to persist the order to Postgres via Kafka");
                });
    }
}
