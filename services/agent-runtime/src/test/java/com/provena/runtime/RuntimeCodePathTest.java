package com.provena.runtime;

import com.provena.testing.CodePathRules;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.provena", importOptions = ImportOption.DoNotIncludeTests.class)
class RuntimeCodePathTest {
  @ArchTest static final ArchRule codeFollowsOnePath = CodePathRules.CODE_FOLLOWS_ONE_PATH;
  @ArchTest static final ArchRule rulesOnlyDecide = CodePathRules.RULES_ONLY_DECIDE;
}
