package com.provena.platform.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Where large content is kept: an S3 bucket, or a folder on a developer's machine. */
@ConfigurationProperties("provena.storage")
public record StorageSettings(String kind, String folder, String bucket, String endpoint) {}
