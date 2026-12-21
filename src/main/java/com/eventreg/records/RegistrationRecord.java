package com.eventreg.records;

import java.time.Instant;
import java.util.Objects;

/**
 * Proof that a participant holds a seat in a session. Immutable.
 *
 * @param recordId sequential record id, e.g. {@code R00001}
 * @param participantId participant id
 * @param participantName participant name
 * @param email participant e-mail address
 * @param sessionId session id
 * @param sessionTitle session title
 * @param registeredAt time the record was created
 * @param processedBy name of the worker thread that processed the request
 */
public record RegistrationRecord(String recordId, String participantId, String participantName,
    String email, String sessionId, String sessionTitle, Instant registeredAt,
    String processedBy) {

  /** Rejects missing values. */
  public RegistrationRecord {
    Objects.requireNonNull(recordId, "recordId");
    Objects.requireNonNull(participantId, "participantId");
    Objects.requireNonNull(sessionId, "sessionId");
    Objects.requireNonNull(registeredAt, "registeredAt");
  }
}
