package com.provena.runtime.live.client;

import com.provena.runtime.live.model.LiveEvent;
import com.provena.spec.SpecJson;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** Keeps the latest events of each run for a day, so a browser can come back and miss nothing. */
@Component
public class LiveEvents {

  private static final Logger log = LoggerFactory.getLogger(LiveEvents.class);
  private static final Duration KEPT_FOR = Duration.ofDays(1);
  private static final Duration KEPT_AFTER_THE_END = Duration.ofMinutes(5);
  private static final String FIELD = "event";

  private final StringRedisTemplate valkey;

  public LiveEvents(StringRedisTemplate valkey) {
    this.valkey = valkey;
  }

  /** Watching is a comfort. If it fails, the run goes on. */
  public void publish(UUID runId, LiveEvent event) {
    try {
      valkey.opsForStream().add(keyOf(runId), Map.of(FIELD, SpecJson.write(event)));
      valkey.expire(keyOf(runId), KEPT_FOR);
    } catch (DataAccessException unavailable) {
      log.warn("A live event of run {} was not shown", runId);
    }
  }

  /** The saved run holds everything now. Browsers get a few minutes to read the last news. */
  public void forgetSoon(UUID runId) {
    try {
      valkey.expire(keyOf(runId), KEPT_AFTER_THE_END);
    } catch (DataAccessException unavailable) {
      log.warn("The live events of run {} stay for a day", runId);
    }
  }

  /** Waits a moment for events that came after the given one. */
  public List<Map.Entry<String, LiveEvent>> readAfter(
      UUID runId, String lastEventId, Duration wait) {
    StreamOffset<String> offset = StreamOffset.create(keyOf(runId), ReadOffset.from(lastEventId));
    List<MapRecord<String, Object, Object>> records =
        valkey.opsForStream().read(StreamReadOptions.empty().block(wait).count(100), offset);
    return records == null ? List.of() : records.stream().map(this::toEntry).toList();
  }

  private Map.Entry<String, LiveEvent> toEntry(MapRecord<String, Object, Object> record) {
    String json = record.getValue().get(FIELD).toString();
    return Map.entry(record.getId().getValue(), SpecJson.read(json, LiveEvent.class));
  }

  private String keyOf(UUID runId) {
    return "live:" + runId;
  }
}
