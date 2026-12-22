package com.provena.contract.knowledge;

/** The judge's verdict, with its reason. */
public record JudgeAnswer(boolean isRight, String reason) {}
