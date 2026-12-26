package com.provena.tools.connection.model;

import java.util.UUID;

/**
 * Gives the token of an app where a person signed in, and gets a new one when the old one ended.
 */
public interface FreshTokens {

  String accessToken(UUID tenantId, Connection connection);
}
