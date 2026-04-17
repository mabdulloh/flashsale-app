package com.mabdulloh.flashsale.common;

import lombok.experimental.UtilityClass;

@UtilityClass
public class ApiConstant {

    // API paths
    public static final String API = "/api";
    public static final String V1 = "/v1";
    public static final String BUY = "/buy";
    public static final String API_BUY_ROUTE = API + V1 + BUY;

    // Redis
    public static final String REDIS_STOCK_KEY_PREFIX = "product:stock:"; // + {productId}
    public static final String REDIS_USER_KEY_PREFIX = "user:bought:";   // + {productId}:{userId}
    public static final String REDIS_SCRIPT_LOCATION = "scripts/decrement_stock.lua";

    // Kafka
    public static final String KAFKA_TOPIC_ORDERS = "flash_sale_orders";

    // Observability
    public static final String METRICS_ENDPOINT = "/actuator/prometheus";

}
