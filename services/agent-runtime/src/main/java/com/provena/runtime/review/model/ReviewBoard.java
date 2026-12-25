package com.provena.runtime.review.model;

import java.util.List;

/** What people think of an agent, and what they should look at next. */
public record ReviewBoard(
    int thumbsUp, int thumbsDown, Agreement agreement, List<ReviewItem> waiting) {}
