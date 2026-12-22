package com.provena.runtime.run.model;

import com.provena.platform.storage.ContentRef;
import com.provena.spec.AgentBundle;
import java.util.List;

/** What a run starts with: the exact signed version of the agent, and the first messages. */
public record RunSetup(
    AgentBundle bundle, List<ContentRef> firstMessages, boolean hasOutsideText) {}
