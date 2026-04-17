package com.mabdulloh.flashsale.common.config;

import com.mabdulloh.flashsale.common.ApiConstant;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;

@Configuration
public class RedisScriptConfig {

    @Bean
    public DefaultRedisScript<Long> decrementStockScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        // This points to src/main/resources/scripts/decrement_stock.lua
        script.setLocation(new ClassPathResource(ApiConstant.REDIS_SCRIPT_LOCATION));
        script.setResultType(Long.class);
        return script;
    }
}