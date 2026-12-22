package com.provena.sandbox.job.rules;

import com.provena.contract.sandbox.SandboxJob;
import com.provena.platform.error.InvalidRequestException;
import com.provena.sandbox.job.model.SandboxSettings;
import com.provena.spec.SpecJson;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Builds the command for a container. Every sandbox gets the same walls. */
public final class ContainerRules {

  private ContainerRules() {}

  public static List<String> command(SandboxJob job, String name, SandboxSettings settings) {
    List<String> command = new ArrayList<>(walls(job, name, settings));
    command.addAll(optionsFor(job.kind(), settings));
    // Only the names stand in the command. The values travel in the environment, so nobody can
    // read them in the list of processes.
    secretNames(job).forEach(secret -> command.addAll(List.of("--env", secret)));
    command.add(imageOf(job, settings));
    return command;
  }

  private static List<String> walls(SandboxJob job, String name, SandboxSettings settings) {
    // Every option stands on its own line, so a missing wall is easy to see.
    return List.of(
        "docker",
        "run",
        "--rm",
        "--interactive",
        "--name",
        name,
        "--label",
        "provena.sandbox=true",
        "--runtime",
        settings.containerRuntime(),
        "--read-only",
        "--tmpfs",
        "/tmp:rw,nosuid,nodev,size=256m",
        "--cap-drop",
        "ALL",
        "--security-opt",
        "no-new-privileges",
        "--pids-limit",
        "256",
        "--cpus",
        "1",
        "--memory",
        job.needs().memoryMb() + "m",
        "--memory-swap",
        job.needs().memoryMb() + "m",
        "--pull",
        job.kind() == SandboxJob.Kind.CUSTOM ? "missing" : "never");
  }

  private static List<String> optionsFor(SandboxJob.Kind kind, SandboxSettings settings) {
    return switch (kind) {
      case CODE -> List.of("--network", "none");
      case BROWSER -> List.of("--network", settings.network(), "--shm-size", "256m");
      case CUSTOM -> List.of("--network", settings.network(), "--user", "65534:65534");
    };
  }

  public static List<String> secretNames(SandboxJob job) {
    return switch (job.kind()) {
      case CODE -> List.of();
      case BROWSER -> List.of("HTTPS_PROXY", "HTTP_PROXY");
      case CUSTOM ->
          List.of(
              "HTTPS_PROXY",
              "HTTP_PROXY",
              "PROVENA_TOKEN",
              "PROVENA_MODEL_URL",
              "PROVENA_TOOLS_URL");
    };
  }

  public static String inputFor(SandboxJob job) {
    return job.kind() == SandboxJob.Kind.CODE
        ? String.valueOf(job.input().get("code"))
        : SpecJson.write(job.input());
  }

  private static String imageOf(SandboxJob job, SandboxSettings settings) {
    return switch (job.kind()) {
      case CODE -> settings.codeImage();
      case BROWSER -> settings.browserImage();
      case CUSTOM -> requireAllowed(job.needs().image(), settings.allowedRegistries());
    };
  }

  private static String requireAllowed(@Nullable String image, List<String> registries) {
    // A name that starts with a dash would be read as an option of Docker.
    boolean isAllowed =
        image != null
            && image.matches("[a-z0-9][A-Za-z0-9._:/@-]*")
            && registries.stream()
                .filter(place -> !place.isBlank())
                // With the slash at the end, "registry.example" cannot match
                // "registry.example.net".
                .map(place -> place.endsWith("/") ? place : place + "/")
                .anyMatch(image::startsWith);
    if (!isAllowed) {
      throw new InvalidRequestException("Images may come only from " + registries);
    }
    return image;
  }
}
