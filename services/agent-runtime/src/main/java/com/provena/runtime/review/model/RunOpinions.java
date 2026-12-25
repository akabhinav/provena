package com.provena.runtime.review.model;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What people think of a run.
 *
 * @param mine the thumb of the person who asks
 * @param review what a colleague decided after a close look
 */
public record RunOpinions(
    @Nullable PersonOpinion mine, List<PersonOpinion> thumbs, @Nullable PersonOpinion review) {}
