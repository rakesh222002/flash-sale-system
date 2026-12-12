-- KEYS[1]: stock:<product-id>
-- KEYS[2]: orders:<order-id>
-- ARGV[1]: user_id
if not ARGV[1] or ARGV[1] == '' then
    return redis.error_reply('USER_ID_REQUIRED')
end

if redis.call('EXISTS', KEYS[2]) == 1 then
    return redis.error_reply('ORDER_ALREADY_EXISTS')
end

local stock = redis.call('GET', KEYS[1])
if not stock then
    return redis.error_reply('STOCK_NOT_FOUND')
end

local quantity = tonumber(stock)
if not quantity or quantity < 0 or quantity ~= math.floor(quantity) then
    return redis.error_reply('INVALID_STOCK')
end

if quantity < 1 then
    return -1
end

local remainingStock = redis.call('DECR', KEYS[1])
redis.call('HSET', KEYS[2], 'user_id', ARGV[1], 'order_status', 'PENDING')
redis.call('EXPIRE', KEYS[2], 300)
return remainingStock
