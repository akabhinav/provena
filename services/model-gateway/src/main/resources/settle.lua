-- Replaces a reservation with the real number of tokens. ARGV: real minus reserved.
for _, key in ipairs(KEYS) do
  if redis.call('EXISTS', key) == 1 then
    redis.call('INCRBY', key, ARGV[1])
  end
end
return 0
