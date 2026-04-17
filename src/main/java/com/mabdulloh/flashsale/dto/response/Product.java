package com.mabdulloh.flashsale.dto.response;

import java.math.BigDecimal;

public record Product(
        Long id,
        String name,
        Integer stockQuantity,
        BigDecimal price) {
}
