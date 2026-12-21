package com.eventreg.model;

import java.util.Objects;

/**
 * Outcome of one registration request. Immutable.
 *
 * @param requestId id of the request
 * @param participantId participant id, empty if the participant was not accepted
 * @param sessionId requested session
 * @param status final status
 * @param message human-readable explanation
 * @param recordId registration record id, empty unless {@link RegistrationStatus#CONFIRMED}
 * @param processedBy name of the consumer thread that processed the request
 */
public record RegistrationResult(String requestId, String participantId, String sessionId,
    RegistrationStatus status, String message, String recordId, String processedBy) {

  /** Rejects missing values. */
  public RegistrationResult {
    Objects.requireNonNull(requestId, "requestId");
    Objects.requireNonNull(status, "status");
    participantId = participantId == null ? "" : participantId;
    recordId = recordId == null ? "" : recordId;
  }

  /** Whether a seat was obtained. */
  public boolean isConfirmed() {
    return status == RegistrationStatus.CONFIRMED;
  }
}
