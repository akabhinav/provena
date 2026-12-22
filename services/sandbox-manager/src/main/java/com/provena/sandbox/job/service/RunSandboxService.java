package com.provena.sandbox.job.service;

import com.provena.contract.sandbox.SandboxJob;
import com.provena.contract.sandbox.SandboxResult;
import com.provena.platform.error.TryAgainLaterException;
import com.provena.sandbox.exit.ExitRights;
import com.provena.sandbox.job.client.ContainerClient;
import com.provena.sandbox.job.model.ContainerRun;
import com.provena.sandbox.job.model.SandboxSettings;
import com.provena.sandbox.job.rules.ContainerRules;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import org.springframework.stereotype.Service;

/** Runs one job in one fresh container. */
@Service
public class RunSandboxService {

  private final SandboxSettings settings;
  private final ContainerClient containerClient;
  private final ExitRights exitRights;
  private final Semaphore places;

  public RunSandboxService(
      SandboxSettings settings, ContainerClient containerClient, ExitRights exitRights) {
    this.settings = settings;
    this.containerClient = containerClient;
    this.exitRights = exitRights;
    this.places = new Semaphore(settings.mostAtOnce());
  }

  public SandboxResult run(SandboxJob job) {
    if (!places.tryAcquire()) {
      throw new TryAgainLaterException("All sandboxes are busy", 15);
    }
    String name = "sandbox-" + UUID.randomUUID();
    String password = exitRights.open(name, sitesFor(job));
    try {
      return containerClient.run(
          new ContainerRun(
              name,
              ContainerRules.command(job, name, settings),
              secretsFor(job, name, password),
              ContainerRules.inputFor(job),
              Duration.ofSeconds(job.needs().seconds())));
    } finally {
      exitRights.close(name);
      places.release();
    }
  }

  /** A custom agent also reaches our two gateways, where its own token limits what it can do. */
  private List<String> sitesFor(SandboxJob job) {
    List<String> sites = new ArrayList<>(job.needs().allowedSites());
    if (job.kind() == SandboxJob.Kind.CUSTOM) {
      sites.add(URI.create(settings.modelUrl()).getHost());
      sites.add(URI.create(settings.toolsUrl()).getHost());
    }
    return sites;
  }

  private Map<String, String> secretsFor(SandboxJob job, String name, String password) {
    String proxy =
        "http://%s:%s@%s:%d".formatted(name, password, settings.proxyHost(), settings.proxyPort());
    Map<String, String> all = new HashMap<>();
    all.put("HTTPS_PROXY", proxy);
    all.put("HTTP_PROXY", proxy);
    all.put("PROVENA_TOKEN", job.token() == null ? "" : job.token());
    all.put("PROVENA_MODEL_URL", settings.modelUrl());
    all.put("PROVENA_TOOLS_URL", settings.toolsUrl());
    all.keySet().retainAll(ContainerRules.secretNames(job));
    return all;
  }
}
