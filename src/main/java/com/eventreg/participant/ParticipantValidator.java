package com.eventreg.participant;

import java.util.Locale;
import java.util.regex.Pattern;

/** Checks and normalises participant details before they are stored. */
public final class ParticipantValidator {

  /** Longest accepted name. */
  public static final int MAX_NAME_LENGTH = 60;

  private static final Pattern EMAIL =
      Pattern.compile("^[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}$");

  /**
   * Returns the trimmed name.
   *
   * @param name raw name
   * @return trimmed name
   * @throws InvalidParticipantException if the name is blank or too long
   */
  public String validName(String name) {
    if (name == null || name.isBlank()) {
      throw new InvalidParticipantException("Participant name is required");
    }
    String trimmed = name.trim();
    if (trimmed.length() > MAX_NAME_LENGTH) {
      throw new InvalidParticipantException(
          "Participant name is longer than " + MAX_NAME_LENGTH + " characters");
    }
    return trimmed;
  }

  /**
   * Returns the e-mail address trimmed and in lower case, so that
   * {@code Ali@Uni.edu} and {@code ali@uni.edu } are the same participant.
   *
   * @param email raw e-mail address
   * @return normalised address
   * @throws InvalidParticipantException if the address is missing or malformed
   */
  public String normalisedEmail(String email) {
    if (email == null || email.isBlank()) {
      throw new InvalidParticipantException("E-mail address is required");
    }
    String normalised = email.trim().toLowerCase(Locale.ROOT);
    if (!EMAIL.matcher(normalised).matches()) {
      throw new InvalidParticipantException("Invalid e-mail address: " + email.trim());
    }
    return normalised;
  }
}
