package com.provena.tools.connection.model;

import java.util.UUID;

/** A connection as people see it. It never includes the secret. */
public record ConnectionView(
    UUID connectionId, String name, Connection.Kind kind, String address) {}
