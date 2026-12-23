package com.provena.models.completion.model;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/** Reads the settings that the gateway really starts with, so tests notice a mistake in them. */
public final class GatewaySettings {

  private GatewaySettings() {}

  public static ModelSettings with(Map<String, ?> variables) {
    StandardEnvironment environment = new StandardEnvironment();
    MutablePropertySources sources = environment.getPropertySources();
    sources.forEach(source -> sources.remove(source.getName()));
    sources.addLast(new MapPropertySource("variables", Map.copyOf(variables)));
    try {
      new YamlPropertySourceLoader()
          .load("settings", new ClassPathResource("application.yml"))
          .forEach(sources::addLast);
    } catch (IOException unreadable) {
      throw new UncheckedIOException(unreadable);
    }
    return Binder.get(environment).bind("provena.models", ModelSettings.class).get();
  }
}
