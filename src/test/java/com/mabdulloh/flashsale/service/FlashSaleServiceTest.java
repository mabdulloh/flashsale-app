package com.mabdulloh.flashsale.service;

import com.mabdulloh.flashsale.common.ApiConstant;
import com.mabdulloh.flashsale.dto.event.OrderEvent;
import com.mabdulloh.flashsale.dto.request.PurchaseRequest;
import com.mabdulloh.flashsale.dto.response.PurchaseResponse;
import com.mabdulloh.flashsale.enums.PurchaseStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FlashSaleServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private KafkaTemplate<String, OrderEvent> kafkaTemplate;

    @Mock
    private DefaultRedisScript<Long> script;

    @InjectMocks
    private FlashSaleService flashSaleService;

    @Captor
    private ArgumentCaptor<OrderEvent> eventCaptor;

    @Captor
    private ArgumentCaptor<List<String>> keysCaptor;

    private final Long productId = 1L;
    private final String userId = "user-123";
    private final PurchaseRequest request = new PurchaseRequest(productId, userId);

    @Test
    @DisplayName("Should return SUCCESS when stock is available and user hasn't bought yet")
    void processPurchase_Success() {
        // Arrange
        // Mock Redis script execution returning success (any value >= 0)
        when(redisTemplate.execute(eq(script), anyList(), anyString()))
                .thenReturn(99L);

        // Act
        PurchaseResponse response = flashSaleService.processPurchase(request);

        // Assert
        assertEquals(PurchaseStatus.SUCCESS, response.status());
        assertEquals("Order accepted. Processing your request.", response.message());

        // Verify Kafka message was sent
        verify(kafkaTemplate, times(1)).send(eq(ApiConstant.KAFKA_TOPIC_ORDERS), eq(userId), any(OrderEvent.class));
    }

    @Test
    @DisplayName("Should return FAILED when stock is exhausted (-1)")
    void processPurchase_OutOfStock() {
        // Arrange
        when(redisTemplate.execute(eq(script), anyList(), anyString()))
                .thenReturn(-1L);

        // Act
        PurchaseResponse response = flashSaleService.processPurchase(request);

        // Assert
        assertEquals(PurchaseStatus.FAILED, response.status());
        assertEquals("Out of stock", response.message());

        // Verify Kafka message was NEVER sent
        verify(kafkaTemplate, never()).send(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("Should return FAILED when user has already purchased (-2)")
    void processPurchase_LimitExceeded() {
        // Arrange
        when(redisTemplate.execute(eq(script), anyList(), anyString()))
                .thenReturn(-2L);

        // Act
        PurchaseResponse response = flashSaleService.processPurchase(request);

        // Assert
        assertEquals(PurchaseStatus.FAILED, response.status());
        assertEquals("Limit exceeded: Already purchased", response.message());

        // Verify Kafka message was NEVER sent
        verify(kafkaTemplate, never()).send(anyString(), anyString(), any());
    }

    @Test
    void processPurchase_redisReturnsNull_shouldReturnErrorAndNotSendKafka() {
        // Arrange
        Long productId = 1L;
        String userId = "user-1";
        PurchaseRequest request = new PurchaseRequest(productId, userId);

        when(redisTemplate.execute(eq(script), anyList(), anyString())).thenReturn(null);

        // Act
        PurchaseResponse response = flashSaleService.processPurchase(request);

        // Assert
        assertEquals(PurchaseStatus.ERROR, response.status());
        assertEquals("Internal Server Error", response.message());

        verify(kafkaTemplate, never()).send(anyString(), anyString(), any());
    }

    @Test
    void processPurchase_shouldSendOrderEventWithCorrectFields() {
        Long productId = 10L;
        String userId = "user-10";
        PurchaseRequest request = new PurchaseRequest(productId, userId);

        when(redisTemplate.execute(eq(script), anyList(), anyString())).thenReturn(5L);

        // Optionally stub kafkaTemplate.send to avoid nulls
        when(kafkaTemplate.send(anyString(), anyString(), any(OrderEvent.class))).thenReturn(null);

        PurchaseResponse response = flashSaleService.processPurchase(request);

        assertEquals(PurchaseStatus.SUCCESS, response.status());

        verify(kafkaTemplate, times(1)).send(eq(ApiConstant.KAFKA_TOPIC_ORDERS), eq(userId), eventCaptor.capture());
        OrderEvent captured = eventCaptor.getValue();

        assertNotNull(captured);
        assertEquals(productId, captured.productId());
        assertEquals(userId, captured.userId());
        assertNotNull(captured.timestamp());
        // timestamp should be recent (optionally check within a few seconds)
        assertTrue(captured.timestamp().isBefore(LocalDateTime.now().plusSeconds(1)));
    }

    @Test
    void processPurchase_shouldCallRedisWithExpectedKeysAndArg() {
        Long productId = 55L;
        String userId = "u-55";
        PurchaseRequest request = new PurchaseRequest(productId, userId);

        when(redisTemplate.execute(eq(script), anyList(), anyString())).thenReturn(7L);

        when(kafkaTemplate.send(anyString(), anyString(), any())).thenReturn(null);

        PurchaseResponse response = flashSaleService.processPurchase(request);
        assertEquals(PurchaseStatus.SUCCESS, response.status());

        verify(redisTemplate, times(1)).execute(eq(script), keysCaptor.capture(), eq("1"));

        List<String> capturedKeys = keysCaptor.getValue();
        assertEquals(2, capturedKeys.size());
        assertEquals(ApiConstant.REDIS_STOCK_KEY_PREFIX + productId, capturedKeys.get(0));
        assertEquals(ApiConstant.REDIS_USER_KEY_PREFIX + productId + ":" + userId, capturedKeys.get(1));
    }

    @Test
    void processPurchase_whenKafkaThrows_shouldPropagateException() {
        Long productId = 20L;
        String userId = "u-20";
        PurchaseRequest request = new PurchaseRequest(productId, userId);

        when(redisTemplate.execute(eq(script), anyList(), anyString())).thenReturn(1L);

        when(kafkaTemplate.send(anyString(), anyString(), any())).thenThrow(new RuntimeException("kafka down"));

        assertThrows(RuntimeException.class, () -> flashSaleService.processPurchase(request));

        verify(kafkaTemplate, times(1)).send(anyString(), anyString(), any());
    }
}
