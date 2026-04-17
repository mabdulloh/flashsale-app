package com.mabdulloh.flashsale.dto.event;

import java.time.LocalDateTime;

public record OrderEvent(Long productId, String userId, LocalDateTime timestamp) {}
