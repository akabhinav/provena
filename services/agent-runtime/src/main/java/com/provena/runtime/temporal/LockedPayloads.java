package com.provena.runtime.temporal;

import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import com.provena.platform.secret.SecretBox;
import io.temporal.api.common.v1.Payload;
import io.temporal.common.converter.DataConverterException;
import io.temporal.payload.codec.PayloadCodec;
import java.util.List;

/** Encrypts everything that Temporal stores, so its database never holds readable business data. */
public class LockedPayloads implements PayloadCodec {

  private static final String OWNER = "temporal";
  private static final String ENCODING = "binary/encrypted";

  private final SecretBox secretBox;

  public LockedPayloads(SecretBox secretBox) {
    this.secretBox = secretBox;
  }

  @Override
  public List<Payload> encode(List<Payload> payloads) {
    return payloads.stream()
        .map(payload ->
            Payload.newBuilder()
                .putMetadata("encoding", ByteString.copyFromUtf8(ENCODING))
                .setData(ByteString.copyFrom(secretBox.lock(OWNER, payload.toByteArray())))
                .build())
        .toList();
  }

  @Override
  public List<Payload> decode(List<Payload> payloads) {
    return payloads.stream().map(this::unlock).toList();
  }

  private Payload unlock(Payload payload) {
    String encoding = payload.getMetadataOrDefault("encoding", ByteString.EMPTY).toStringUtf8();
    if (!ENCODING.equals(encoding)) {
      return payload;
    }
    try {
      return Payload.parseFrom(secretBox.unlock(OWNER, payload.getData().toByteArray()));
    } catch (InvalidProtocolBufferException broken) {
      throw new DataConverterException(broken);
    }
  }
}
