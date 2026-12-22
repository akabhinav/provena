package com.provena.tools.call.client;

import com.provena.tools.call.model.PreparedCall;
import com.provena.tools.connection.model.Connection;

/** Talks to one kind of business app. */
public interface AppClient {

  Connection.Kind kind();

  /** Performs the action. Throws OutcomeUnknownException if nobody can tell whether it happened. */
  AppResult send(Connection connection, PreparedCall call);

  /** Asks the app whether an earlier try of this same call happened. */
  AppLookup lookUp(Connection connection, PreparedCall call);
}
