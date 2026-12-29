local capacity = tonumber(ARGV[1])
local refill_ms = tonumber(ARGV[2])

-- current time in milliseconds, from Redis's clock
local t = redis.call('TIME')
local now = t[1] * 1000 + math.floor(t[2] / 1000)

-- read the bucket; a new user starts full
local data = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
local tokens = tonumber(data[1]) or capacity
local ts = tonumber(data[2]) or now

-- add the tokens earned since the last request, up to the maximum
tokens = math.min(capacity, tokens + (now - ts) / refill_ms)

local allowed, retry = 0, 0
if tokens >= 1 then
    tokens = tokens - 1
    allowed = 1
else
    retry = math.ceil((1 - tokens) * refill_ms / 1000)
end

-- save, and delete idle buckets once they would be full again
redis.call('HSET', KEYS[1], 'tokens', tokens, 'ts', now)
redis.call('PEXPIRE', KEYS[1], capacity * refill_ms)
return {allowed, retry,math.floor(tokens)}