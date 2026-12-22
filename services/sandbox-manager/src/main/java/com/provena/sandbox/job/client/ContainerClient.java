package com.provena.sandbox.job.client;

import com.provena.contract.sandbox.SandboxResult;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.sandbox.job.model.ContainerRun;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Starts one container, feeds it its input, and always removes it at the end. */
@Component
public class ContainerClient {

  private static final Logger log = LoggerFactory.getLogger(ContainerClient.class);
  private static final int MOST_OUTPUT = 200_000;
  private static final int GOODBYE_SECONDS = 10;

  public SandboxResult run(ContainerRun run) {
    ProcessBuilder builder = new ProcessBuilder(run.command());
    builder.environment().putAll(run.secrets());
    try (ExecutorService readers = Executors.newVirtualThreadPerTaskExecutor()) {
      Process process = builder.start();
      Future<String> output = readers.submit(() -> readSome(process.getInputStream()));
      Future<String> errors = readers.submit(() -> readSome(process.getErrorStream()));
      readers.submit(() -> feed(process, run.input()));
      boolean isFinished = process.waitFor(run.limit().toMillis(), TimeUnit.MILLISECONDS);
      if (!isFinished) {
        remove(run.name());
        // The Docker client ends by itself once its container is gone, and so do its streams.
        process.waitFor(GOODBYE_SECONDS, TimeUnit.SECONDS);
        return new SandboxResult(
            false,
            output.get(),
            errors.get(),
            -1,
            "It took longer than " + run.limit().toSeconds() + " seconds");
      }
      int exitCode = process.exitValue();
      return new SandboxResult(true, output.get(), errors.get(), exitCode, reasonFor(exitCode));
    } catch (IOException | ExecutionException failure) {
      remove(run.name());
      throw new TryAgainLaterException("The sandbox could not be started", 10);
    } catch (InterruptedException stopped) {
      remove(run.name());
      Thread.currentThread().interrupt();
      throw new TryAgainLaterException("The sandbox server is stopping", 10);
    }
  }

  private String reasonFor(int exitCode) {
    return switch (exitCode) {
      case 0 -> "Finished";
      case 137 -> "It used more memory than it may";
      default -> "The program ended with an error";
    };
  }

  /** Reads to the end, but keeps only the first part. A flood of output cannot fill our memory. */
  private String readSome(InputStream stream) throws IOException {
    byte[] kept = stream.readNBytes(MOST_OUTPUT);
    stream.transferTo(OutputStream.nullOutputStream());
    return new String(kept, StandardCharsets.UTF_8);
  }

  private Void feed(Process process, String input) {
    try (OutputStream stream = process.getOutputStream()) {
      stream.write(input.getBytes(StandardCharsets.UTF_8));
    } catch (IOException closed) {
      // The program ended without reading all of its input. Its exit code tells the rest.
    }
    return null;
  }

  private void remove(String name) {
    try {
      new ProcessBuilder("docker", "rm", "--force", name)
          .redirectErrorStream(true)
          .redirectOutput(ProcessBuilder.Redirect.DISCARD)
          .start()
          .waitFor(20, TimeUnit.SECONDS);
    } catch (IOException failure) {
      log.error("The sandbox {} could not be removed", name, failure);
    } catch (InterruptedException stopped) {
      Thread.currentThread().interrupt();
    }
  }
}
