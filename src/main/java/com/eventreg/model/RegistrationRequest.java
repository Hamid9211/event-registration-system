package com.eventreg.model;

import java.util.Objects;

/**
 * A participant's request to register for one session. Immutable.
 *
 * @param requestId request id, e.g. {@code Q0001}
 * @param participantName name entered by the participant
 * @param participantEmail e-mail address entered by the participant
 * @param sessionId requested session
 */
public record RegistrationRequest(String requestId, String participantName,
    String participantEmail, String sessionId) {

  /** Rejects a missing request id. */
  public RegistrationRequest {
    Objects.requireNonNull(requestId, "requestId");
  }
}
