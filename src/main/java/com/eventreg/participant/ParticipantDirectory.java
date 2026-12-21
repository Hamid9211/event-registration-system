package com.eventreg.participant;

import com.eventreg.model.Participant;
import java.util.Optional;

/**
 * Participant registration module. Other modules depend only on this interface.
 */
public interface ParticipantDirectory {

  /**
   * Registers a participant, or returns the existing one with the same e-mail address.
   * Safe to call from many threads at once.
   *
   * @param name participant name
   * @param email participant e-mail address
   * @return the registered participant
   * @throws InvalidParticipantException if the details are not valid
   */
  Participant register(String name, String email);

  /**
   * Finds a participant by e-mail address (case-insensitive).
   *
   * @param email e-mail address
   * @return the participant, if registered
   */
  Optional<Participant> findByEmail(String email);

  /** Number of registered participants. */
  int count();
}
