package com.provena.studio.agent.service;

import com.provena.platform.error.NotFoundException;
import com.provena.spec.SpecJson;
import com.provena.studio.agent.model.Template;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Service;

/** Offers ready examples. They are files in this service, so each release tests them. */
@Service
public class TemplateService {

  private final Map<String, Template> templates;

  public TemplateService(ResourcePatternResolver resources) throws IOException {
    Map<String, Template> found = new TreeMap<>();
    for (Resource file : resources.getResources("classpath:/templates/**/*.json")) {
      Template template = SpecJson.MAPPER.readValue(file.getContentAsByteArray(), Template.class);
      found.put(template.id(), template);
    }
    this.templates = Collections.unmodifiableMap(found);
  }

  public Collection<Template> list() {
    return templates.values();
  }

  public Template require(String templateId) {
    return Optional.ofNullable(templates.get(templateId))
        .orElseThrow(() -> new NotFoundException("The template"));
  }
}
