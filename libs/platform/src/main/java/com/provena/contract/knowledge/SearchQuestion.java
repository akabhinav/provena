package com.provena.contract.knowledge;

import java.util.List;

/** A search in a company's knowledge. The person's rights come from the token, not from here. */
public record SearchQuestion(List<String> collections, String query, int limit) {}
