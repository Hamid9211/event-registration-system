package com.eventreg.registration;

import com.eventreg.model.RegistrationRequest;
import com.eventreg.model.RegistrationResult;

/** Handles one registration request. The processing module depends only on this interface. */
@FunctionalInterface
public interface RegistrationHandler {

  /**
   * Processes a request completely (participant, seat, record).
   *
   * @param request the request
   * @return the outcome, never {@code null}
   */
  RegistrationResult handle(RegistrationRequest request);
}
