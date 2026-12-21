package com.eventreg.model;

/** Final status of a registration request. */
public enum RegistrationStatus {
  /** Seat reserved and registration record created. */
  CONFIRMED,
  /** The participant was already registered for this session. */
  DUPLICATE,
  /** No free seat was left. */
  SESSION_FULL,
  /** The requested session does not exist. */
  UNKNOWN_SESSION,
  /** Name or e-mail address was not valid. */
  INVALID_PARTICIPANT,
  /** Unexpected error while processing the request. */
  FAILED
}
