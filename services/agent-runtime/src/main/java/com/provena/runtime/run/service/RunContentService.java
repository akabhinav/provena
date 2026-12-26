package com.provena.runtime.run.service;

import com.provena.contract.completion.ChatMessage;
import com.provena.platform.storage.ContentRef;
import com.provena.platform.storage.ObjectStore;
import com.provena.runtime.run.model.RunPlan;
import com.provena.runtime.run.model.ToolAsk;
import com.provena.runtime.run.rules.PromptRules;
import com.provena.spec.SpecJson;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Saves and loads the texts of a run. The workflow itself only sees where they are. */
@Service
public class RunContentService {

  private static final int LONGEST_RESULT = 100_000;

  private final ObjectStore objectStore;

  public RunContentService(ObjectStore objectStore) {
    this.objectStore = objectStore;
  }

  public ContentRef saveInput(UUID tenantId, UUID runId, String input, boolean isOutsideText) {
    return objectStore.putText(tenantId, keyOf(runId, "input"), input, isOutsideText);
  }

  public ContentRef saveToolAnswers(UUID tenantId, UUID runId, Map<String, Object> answers) {
    return objectStore.putText(
        tenantId, keyOf(runId, "tool-answers"), SpecJson.write(answers), false);
  }

  public ContentRef saveWhatPeopleDid(UUID tenantId, UUID runId, String text) {
    return objectStore.putText(tenantId, keyOf(runId, "people-did"), text, true);
  }

  public ContentRef saveText(RunPlan plan, String name, String text) {
    return objectStore.putText(plan.tenantId(), keyOf(plan.runId(), name), text, false);
  }

  public ContentRef saveMessage(RunPlan plan, String name, ChatMessage message) {
    return saveText(plan, name + "-message", SpecJson.write(message));
  }

  /** Text from outside gets a frame, so the model can tell information from instructions. */
  public ContentRef saveToolMessage(ToolAsk ask, String text, boolean isOutsideText) {
    String shorter =
        text.length() > LONGEST_RESULT
            ? text.substring(0, LONGEST_RESULT) + "\n[cut off here]"
            : text;
    String framed = isOutsideText ? PromptRules.frameOutsideText(shorter) : shorter;
    ChatMessage message =
        new ChatMessage(ChatMessage.Role.TOOL, framed, List.of(), ask.requestId());
    return saveMessage(ask.plan(), nameOf(ask.callId()), message);
  }

  public List<ChatMessage> loadMessages(UUID tenantId, List<ContentRef> refs) {
    return refs.stream()
        .map(ref -> SpecJson.read(objectStore.getText(tenantId, ref), ChatMessage.class))
        .toList();
  }

  public String load(UUID tenantId, ContentRef ref) {
    return objectStore.getText(tenantId, ref);
  }

  /** The part of a call ID after the run ID, with only characters that every storage allows. */
  public static String nameOf(String callId) {
    return callId.substring(callId.indexOf(':') + 1).replaceAll("[^A-Za-z0-9_-]", "-");
  }

  /** Everything of a run stands in one folder, so it can also be deleted together. */
  public static String folderOf(UUID runId) {
    return "runs/" + runId + "/";
  }

  private String keyOf(UUID runId, String name) {
    return folderOf(runId) + name;
  }
}
