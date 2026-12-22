package com.provena.contract.knowledge;

/** Asks the AI judge to score an answer by a written rule. */
public record JudgeQuestion(String rule, String input, String answer) {}
