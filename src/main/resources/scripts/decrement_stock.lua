local stock_key = KEYS[1]
local user_limit_key = KEYS[2] -- "user:bought:product_id:user_id"
local quantity = tonumber(ARGV[1])

-- 1. Check if user already bought this item
if redis.call('exists', user_limit_key) == 1 then
    return -2 -- Code for "User already purchased"
end

-- 2. Check stock
local current_stock = tonumber(redis.call('get', stock_key))
if current_stock and current_stock >= quantity then
    -- 3. Atomic Decrement and Mark User as "Purchased"
    redis.call('decrby', stock_key, quantity)
    redis.call('setex', user_limit_key, 3600, "1") -- Lock user for 1 hour
    return redis.call('get', stock_key)
else
    return -1 -- Code for "Out of stock"
end