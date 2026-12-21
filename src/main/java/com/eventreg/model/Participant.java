package com.eventreg.model;

import java.util.Objects;

/**
 * A conference participant. Immutable, so it can be shared between threads.
 *
 * @param id generated participant id, e.g. {@code P0001}
 * @param name full name
 * @param email normalised (trimmed, lower-case) e-mail address, unique per participant
 */
public record Participant(String id, String name, String email) {

  /** Rejects missing values. */
  public Participant {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(email, "email");
  }
}
