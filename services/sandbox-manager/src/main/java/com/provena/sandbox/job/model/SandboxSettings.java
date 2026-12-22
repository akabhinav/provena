package com.provena.sandbox.job.model;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** How sandboxes are run on this machine. */
@ConfigurationProperties("provena.sandbox")
public record SandboxSettings(
    String containerRuntime,
    String codeImage,
    String browserImage,
    List<String> allowedRegistries,
    String network,
    String proxyHost,
    int proxyPort,
    String modelUrl,
    String toolsUrl,
    int mostAtOnce) {}
