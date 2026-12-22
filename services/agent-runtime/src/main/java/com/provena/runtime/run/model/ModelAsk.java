package com.provena.runtime.run.model;

import com.provena.spec.FixedStep.FieldType;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * One question to the model. A fixed workflow gives its own prompt and offers no tools, but it may
 * ask for named fields.
 */
public record ModelAsk(
    RunPlan plan,
    RunProgress progress,
    String stepKey,
    @Nullable String prompt,
    Map<String, FieldType> fields) {

  public ModelAsk {
    fields = fields == null ? Map.of() : fields;
  }
}
