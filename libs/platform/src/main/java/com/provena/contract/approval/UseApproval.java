package com.provena.contract.approval;

/** Asks to use an approval for one exact action. */
public record UseApproval(String fingerprint, String callId) {}
