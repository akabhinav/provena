package com.provena.runtime.run.client;

import com.provena.contract.completion.CompletionResponse;
import com.provena.runtime.run.model.RunPlan;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Records each step as a trace. The trace ID is the run ID, so a run is easy to find. */
@Component
public class RunTracer {

  private final Tracer tracer;

  public RunTracer(OpenTelemetry telemetry) {
    this.tracer = telemetry.getTracer("provena.agent-runtime");
  }

  public Span open(RunPlan plan, String name) {
    return tracer
        .spanBuilder(name)
        .setParent(Context.root().with(Span.wrap(parentOf(plan.runId()))))
        .setAttribute("gen_ai.agent.id", plan.agentId().toString())
        .setAttribute("provena.tenant_id", plan.tenantId().toString())
        .setAttribute("provena.agent_version", plan.version())
        .setAttribute("provena.mode", plan.mode().name())
        .startSpan();
  }

  public void closeModel(Span span, CompletionResponse response) {
    span.setAttribute("gen_ai.operation.name", "chat");
    span.setAttribute("gen_ai.response.model", response.model());
    span.setAttribute("gen_ai.usage.input_tokens", response.usage().inputTokens());
    span.setAttribute("gen_ai.usage.output_tokens", response.usage().outputTokens());
    span.setAttribute("provena.cost", response.usage().cost().doubleValue());
    span.end();
  }

  public void closeTool(Span span, String tool, String status) {
    span.setAttribute("gen_ai.operation.name", "execute_tool");
    span.setAttribute("gen_ai.tool.name", tool);
    span.setAttribute("provena.outcome", status);
    span.end();
  }

  private SpanContext parentOf(UUID runId) {
    String traceId = runId.toString().replace("-", "");
    return SpanContext.createFromRemoteParent(
        traceId, traceId.substring(16), TraceFlags.getSampled(), TraceState.getDefault());
  }
}
