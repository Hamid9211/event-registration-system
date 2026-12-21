package com.eventreg.session;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Creates and looks up conference sessions. Thread-safe. */
public final class SessionManager implements SessionCatalog {

  private final Map<String, ConferenceSession> sessions = new ConcurrentHashMap<>();

  /**
   * Creates a session.
   *
   * @param id unique session id
   * @param title session title
   * @param capacity number of seats
   * @return the new session
   * @throws IllegalArgumentException if the id is already used or the values are invalid
   */
  public ConferenceSession createSession(String id, String title, int capacity) {
    ConferenceSession session = new ConferenceSession(id, title, capacity);
    if (sessions.putIfAbsent(id, session) != null) {
      throw new IllegalArgumentException("Session already exists: " + id);
    }
    return session;
  }

  @Override
  public Optional<ConferenceSession> find(String sessionId) {
    return sessionId == null ? Optional.empty() : Optional.ofNullable(sessions.get(sessionId));
  }

  @Override
  public List<ConferenceSession> all() {
    return sessions.values().stream()
        .sorted(Comparator.comparing(ConferenceSession::getId))
        .toList();
  }
}
