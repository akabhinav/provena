package com.provena.platform.storage;

import com.provena.platform.error.InvalidRequestException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Keeps content in a local folder. For development only. */
@Component
@ConditionalOnProperty(name = "provena.storage.kind", havingValue = "file")
public class FileObjectStore implements ObjectStore {

  private final Path root;

  public FileObjectStore(StorageSettings settings) {
    this.root = Path.of(settings.folder()).toAbsolutePath().normalize();
  }

  @Override
  public void put(String key, byte[] content) {
    Path file = fileFor(key);
    try {
      Files.createDirectories(file.getParent());
      Path unfinished = Files.createTempFile(file.getParent(), "upload", ".tmp");
      Files.write(unfinished, content);
      // A reader sees the whole file or none of it.
      Files.move(
          unfinished, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException error) {
      throw new UncheckedIOException(error);
    }
  }

  @Override
  public Optional<byte[]> get(String key) {
    Path file = fileFor(key);
    try {
      return Files.exists(file) ? Optional.of(Files.readAllBytes(file)) : Optional.empty();
    } catch (IOException error) {
      throw new UncheckedIOException(error);
    }
  }

  @Override
  public void deleteAll(String start) {
    Path folder = fileFor(start);
    if (!Files.isDirectory(folder)) {
      return;
    }
    try (Stream<Path> files = Files.walk(folder)) {
      // The files of a folder come after it, so the reversed order empties it first.
      for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
        Files.deleteIfExists(file);
      }
    } catch (IOException error) {
      throw new UncheckedIOException(error);
    }
  }

  private Path fileFor(String key) {
    Path file = root.resolve(key).normalize();
    if (!file.startsWith(root)) {
      throw new InvalidRequestException("This storage key is not allowed");
    }
    return file;
  }
}
