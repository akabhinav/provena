package com.provena.sandbox.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.provena.contract.sandbox.SandboxJob;
import com.provena.contract.sandbox.SandboxResult;
import com.provena.platform.error.InvalidRequestException;
import com.provena.sandbox.exit.ExitRights;
import com.provena.sandbox.job.client.ContainerClient;
import com.provena.sandbox.job.model.ContainerRun;
import com.provena.sandbox.job.model.SandboxSettings;
import com.provena.spec.SandboxNeeds;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Starts real containers and tries to break out of them. */
class RunSandboxServiceTest {

  private static final SandboxSettings SETTINGS =
      new SandboxSettings(
          "runc",
          "python:3.14.11-slim-trixie",
          "none",
          List.of("registry.example"),
          "none",
          "localhost",
          0,
          "http://model-gateway:8083/sandbox",
          "http://tool-gateway:8082/sandbox",
          5);

  private final RunSandboxService service =
      new RunSandboxService(SETTINGS, new PlainPythonClient(), new ExitRights());

  /**
   * The normal image starts Python by itself. This test uses the plain one, so it adds the command.
   */
  private static final class PlainPythonClient extends ContainerClient {
    @Override
    public SandboxResult run(ContainerRun run) {
      List<String> command = new ArrayList<>(run.command());
      command.addAll(List.of("python", "-I", "-"));
      return super.run(
          new ContainerRun(run.name(), command, run.secrets(), run.input(), run.limit()));
    }
  }

  /** The service itself never loads an image while somebody waits, so the test does it before. */
  @BeforeAll
  static void loadTheImage() throws IOException, InterruptedException {
    Process pull = new ProcessBuilder("docker", "pull", "--quiet", SETTINGS.codeImage()).start();
    assertThat(pull.waitFor(2, TimeUnit.MINUTES)).isTrue();
    assertThat(pull.exitValue()).isZero();
  }

  @Test
  void aProgramRunsAndItsOutputComesBack() {
    SandboxResult result = run("print(6 * 7)", 20);
    assertThat(result.output()).isEqualTo("42\n");
    assertThat(result.exitCode()).isZero();
  }

  @Test
  void aProgramHasNoNetwork() {
    SandboxResult result =
        run("import socket; socket.create_connection(('1.1.1.1', 443), timeout=3)", 20);
    assertThat(result.exitCode()).isNotZero();
    assertThat(result.errors()).contains("Network is unreachable");
  }

  @Test
  void aProgramCannotChangeItsImage() {
    assertThat(run("open('/usr/x', 'w')", 20).errors()).contains("Read-only file system");
  }

  @Test
  void aProgramThatNeverEndsIsRemoved() {
    SandboxResult result = run("while True: pass", 3);
    assertThat(result.isFinished()).isFalse();
    assertThat(result.reason()).contains("3 seconds");
  }

  @Test
  void aProgramThatEatsMemoryIsStopped() {
    SandboxResult result = run("x = bytearray(900 * 1024 * 1024)", 20);
    assertThat(result.exitCode()).isNotZero();
  }

  @Test
  void anImageFromAnUnknownPlaceIsRefused() {
    List<String> strangers = List.of("docker.io/library/alpine", "registry.example.evil.net/agent");
    for (String image : strangers) {
      SandboxNeeds needs = new SandboxNeeds(image, null, 5, 128);
      SandboxJob job = new SandboxJob("1", SandboxJob.Kind.CUSTOM, Map.of(), needs, null);
      assertThatThrownBy(() -> service.run(job)).isInstanceOf(InvalidRequestException.class);
    }
  }

  private SandboxResult run(String code, int seconds) {
    SandboxNeeds needs = new SandboxNeeds(null, null, seconds, 256);
    return service.run(
        new SandboxJob("1", SandboxJob.Kind.CODE, Map.of("code", code), needs, null));
  }
}
