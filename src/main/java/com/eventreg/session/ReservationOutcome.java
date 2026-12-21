package com.eventreg.session;

/** Result of trying to reserve a seat in a session. */
public enum ReservationOutcome {
  /** A seat was reserved for the participant. */
  RESERVED,
  /** All seats are taken. */
  SESSION_FULL
}
