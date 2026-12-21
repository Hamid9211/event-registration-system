package com.eventreg.participant;

/** Thrown when a participant's name or e-mail address is not acceptable. */
public class InvalidParticipantException extends IllegalArgumentException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message what is wrong with the input
   */
  public InvalidParticipantException(String message) {
    super(message);
  }
}
