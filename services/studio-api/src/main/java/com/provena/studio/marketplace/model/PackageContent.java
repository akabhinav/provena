package com.provena.studio.marketplace.model;

import com.provena.contract.evaluation.TestCase;
import com.provena.spec.AgentSpec;
import com.provena.spec.ToolDescription;
import java.util.List;

/** What is inside a package. It holds no data, no secrets and no names of people. */
public record PackageContent(AgentSpec spec, List<ToolDescription> tools, List<TestCase> tests) {}
