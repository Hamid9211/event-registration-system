package com.eventreg.session;

import java.util.List;
import java.util.Optional;

/** Session management module as seen by the rest of the system. */
public interface SessionCatalog {

  /**
   * Finds a session.
   *
   * @param sessionId session id
   * @return the session, if it exists
   */
  Optional<ConferenceSession> find(String sessionId);

  /** All sessions, sorted by id. */
  List<ConferenceSession> all();
}
