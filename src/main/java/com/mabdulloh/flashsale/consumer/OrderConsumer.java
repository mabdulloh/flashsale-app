package com.mabdulloh.flashsale.consumer;

import com.mabdulloh.flashsale.common.ApiConstant;
import com.mabdulloh.flashsale.dto.event.OrderEvent;
import com.mabdulloh.flashsale.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@RequiredArgsConstructor
@Component
public class OrderConsumer {

    private final OrderService orderService;

    @KafkaListener(topics = ApiConstant.KAFKA_TOPIC_ORDERS, groupId = "flash-sale-group")
    public void consume(OrderEvent event) {
        log.info("Received order event for processing: User {} bought Product {}",
                event.userId(), event.productId());

        try {
            orderService.createNewOrder(event);
            log.info("Order successfully persisted to PostgreSQL for User {}", event.userId());
        } catch (Exception e) {
            log.error("Failed to persist order for User {}: {}", event.userId(), e.getMessage());
            // In a real "show-off" project, you'd send this to a Dead Letter Topic (DLT) here
        }
    }
}