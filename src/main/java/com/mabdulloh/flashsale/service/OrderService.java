package com.mabdulloh.flashsale.service;

import com.mabdulloh.flashsale.dto.event.OrderEvent;
import com.mabdulloh.flashsale.entity.OrderEntity;
import com.mabdulloh.flashsale.enums.OrderStatus;
import com.mabdulloh.flashsale.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductService productService;

    public void createNewOrder(OrderEvent event) {
        var newOrder = toOrderEntity(event, OrderStatus.CREATED);
        orderRepository.save(newOrder);
        // save first, then decrease the qty
        decreaseProductQuantity(event.productId());
    }

    private OrderEntity toOrderEntity(OrderEvent event, OrderStatus status) {
        return new OrderEntity()
                .setProductId(event.productId())
                .setUserId(event.userId())
                .setStatus(status);
    }

    private void decreaseProductQuantity(Long productId) {
        productService.updateProductStockQuantity(productId, -1);
    }
}
