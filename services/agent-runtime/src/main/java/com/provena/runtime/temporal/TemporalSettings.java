package com.provena.runtime.temporal;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Where Temporal is, and which queues this process works on. */
@ConfigurationProperties("provena.temporal")
public record TemporalSettings(String address, String namespace, List<String> queues) {}
