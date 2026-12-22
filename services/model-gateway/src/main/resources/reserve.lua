-- KEYS: one counter per budget. ARGV: tokens, then for each key its limit and its lifetime in seconds.
local tokens = tonumber(ARGV[1])
for i, key in ipairs(KEYS) do
  local used = tonumber(redis.call('GET', key) or '0')
  if used + tokens > tonumber(ARGV[i * 2]) then
    return i            -- this budget is full, and nothing was reserved
  end
end
for i, key in ipairs(KEYS) do
  redis.call('INCRBY', key, tokens)
  redis.call('EXPIRE', key, ARGV[i * 2 + 1], 'NX')
end
return 0
