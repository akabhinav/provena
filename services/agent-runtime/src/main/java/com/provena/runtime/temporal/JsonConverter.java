package com.provena.runtime.temporal;

import com.google.protobuf.ByteString;
import com.provena.spec.SpecJson;
import io.temporal.api.common.v1.Payload;
import io.temporal.common.converter.PayloadConverter;
import java.lang.reflect.Type;
import java.util.Optional;

/** Writes workflow data with the same JSON rules as the rest of the platform. */
public class JsonConverter implements PayloadConverter {

  private static final String ENCODING = "json/plain";

  @Override
  public String getEncodingType() {
    return ENCODING;
  }

  @Override
  public Optional<Payload> toData(Object value) {
    return Optional.of(
        Payload.newBuilder()
            .putMetadata("encoding", ByteString.copyFromUtf8(ENCODING))
            .setData(ByteString.copyFrom(SpecJson.MAPPER.writeValueAsBytes(value)))
            .build());
  }

  @Override
  public <T> T fromData(Payload content, Class<T> valueClass, Type valueType) {
    return SpecJson.MAPPER.readValue(
        content.getData().toByteArray(), SpecJson.MAPPER.constructType(valueType));
  }
}
