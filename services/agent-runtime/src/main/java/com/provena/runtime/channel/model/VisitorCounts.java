package com.provena.runtime.channel.model;

/** How many messages came in the last minute from one visitor, and in 24 hours from all. */
public record VisitorCounts(long ofVisitorInMinute, long ofAllInDay) {}
