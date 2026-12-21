package com.eventreg.participant;

import com.eventreg.model.Participant;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe participant store. {@link ConcurrentHashMap#computeIfAbsent} makes
 * "check whether the e-mail exists, otherwise create the participant" one atomic step, so two
 * threads registering the same person at the same moment still get a single participant.
 */
public final class InMemoryParticipantDirectory implements ParticipantDirectory {

  private final Map<String, Participant> byEmail = new ConcurrentHashMap<>();
  private final AtomicInteger nextId = new AtomicInteger(1);
  private final ParticipantValidator validator;

  /** Creates an empty directory with the default validator. */
  public InMemoryParticipantDirectory() {
    this(new ParticipantValidator());
  }

  /**
   * Creates an empty directory.
   *
   * @param validator validator for names and e-mail addresses
   */
  public InMemoryParticipantDirectory(ParticipantValidator validator) {
    this.validator = Objects.requireNonNull(validator);
  }

  @Override
  public Participant register(String name, String email) {
    String validName = validator.validName(name);
    String key = validator.normalisedEmail(email);
    return byEmail.computeIfAbsent(key,
        k -> new Participant(String.format("P%04d", nextId.getAndIncrement()), validName, k));
  }

  @Override
  public Optional<Participant> findByEmail(String email) {
    if (email == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(byEmail.get(email.trim().toLowerCase(Locale.ROOT)));
  }

  @Override
  public int count() {
    return byEmail.size();
  }
}
