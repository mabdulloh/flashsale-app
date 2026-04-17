package com.mabdulloh.flashsale.service;

import com.mabdulloh.flashsale.dto.event.OrderEvent;
import com.mabdulloh.flashsale.dto.request.PurchaseRequest;
import com.mabdulloh.flashsale.dto.response.PurchaseResponse;
import com.mabdulloh.flashsale.enums.PurchaseStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import com.mabdulloh.flashsale.common.ApiConstant;

@Service
@RequiredArgsConstructor
public class FlashSaleService {

    private final StringRedisTemplate redisTemplate;
    private final KafkaTemplate<String, OrderEvent> kafkaTemplate;
    private final DefaultRedisScript<Long> script;

    public PurchaseResponse processPurchase(PurchaseRequest request) {
        String stockKey = ApiConstant.REDIS_STOCK_KEY_PREFIX + request.productId();
        String userKey = ApiConstant.REDIS_USER_KEY_PREFIX + request.productId() + ":" + request.userId();

        // 1. Execute Lua Script for Atomic Check & Decrement
        Long result = redisTemplate.execute(script, List.of(stockKey, userKey), "1");

        if (result == null) return new PurchaseResponse("Internal Server Error", PurchaseStatus.ERROR);

        return switch (result.intValue()) {
            case -1 -> new PurchaseResponse("Out of stock", PurchaseStatus.FAILED);
            case -2 -> new PurchaseResponse("Limit exceeded: Already purchased", PurchaseStatus.FAILED);
            default -> {
                // 2. Fire and Forget to Kafka
                OrderEvent event = new OrderEvent(request.productId(), request.userId(), LocalDateTime.now());
                kafkaTemplate.send(ApiConstant.KAFKA_TOPIC_ORDERS, request.userId(), event);

                yield new PurchaseResponse("Order accepted. Processing your request.", PurchaseStatus.SUCCESS);
            }
        };
    }
}
