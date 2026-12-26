package com.provena.platform.storage;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;

/** Keeps content in an S3-compatible bucket. The bucket itself encrypts it at rest. */
@Component
@ConditionalOnProperty(name = "provena.storage.kind", havingValue = "s3")
public class S3ObjectStore implements ObjectStore {

  private final S3Client s3;
  private final String bucket;

  public S3ObjectStore(StorageSettings settings) {
    this.bucket = settings.bucket();
    S3ClientBuilder builder = S3Client.builder().forcePathStyle(true);
    if (!settings.endpoint().isBlank()) {
      builder.endpointOverride(URI.create(settings.endpoint()));
    }
    this.s3 = builder.build();
  }

  @Override
  public void put(String key, byte[] content) {
    s3.putObject(request -> request.bucket(bucket).key(key), RequestBody.fromBytes(content));
  }

  @Override
  public Optional<byte[]> get(String key) {
    try {
      return Optional.of(
          s3.getObjectAsBytes(request -> request.bucket(bucket).key(key)).asByteArray());
    } catch (NoSuchKeyException missing) {
      return Optional.empty();
    }
  }

  @Override
  public void deleteAll(String start) {
    for (var page : s3.listObjectsV2Paginator(request -> request.bucket(bucket).prefix(start))) {
      List<ObjectIdentifier> found =
          page.contents().stream()
              .map(object -> ObjectIdentifier.builder().key(object.key()).build())
              .toList();
      if (!found.isEmpty()) {
        DeleteObjectsResponse answer =
            s3.deleteObjects(
                request -> request.bucket(bucket).delete(all -> all.objects(found).quiet(true)));
        if (!answer.errors().isEmpty()) {
          throw new IllegalStateException("Not deleted: " + answer.errors().getFirst().key());
        }
      }
    }
  }
}
