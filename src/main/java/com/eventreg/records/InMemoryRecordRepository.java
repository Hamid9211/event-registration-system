package com.eventreg.records;

import com.eventreg.model.Participant;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentNavigableMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Thread-safe record store. Ids come from an {@link AtomicLong}, and records are kept in a
 * {@link ConcurrentSkipListMap}, which is sorted by record id and safe for concurrent writers.
 */
public final class InMemoryRecordRepository implements RecordRepository {

  private final ConcurrentNavigableMap<String, RegistrationRecord> records =
      new ConcurrentSkipListMap<>();
  private final AtomicLong nextId = new AtomicLong(1);
  private final Clock clock;

  /** Creates an empty repository that uses the system clock. */
  public InMemoryRecordRepository() {
    this(Clock.systemUTC());
  }

  /**
   * Creates an empty repository.
   *
   * @param clock clock for the registration time (a fixed clock in tests)
   */
  public InMemoryRecordRepository(Clock clock) {
    this.clock = Objects.requireNonNull(clock);
  }

  @Override
  public RegistrationRecord create(Participant participant, String sessionId,
      String sessionTitle, String processedBy) {
    Objects.requireNonNull(participant, "participant");
    String id = String.format("R%05d", nextId.getAndIncrement());
    RegistrationRecord rec = new RegistrationRecord(id, participant.id(), participant.name(),
        participant.email(), sessionId, sessionTitle, clock.instant(), processedBy);
    records.put(id, rec);
    return rec;
  }

  @Override
  public List<RegistrationRecord> findAll() {
    return List.copyOf(records.values());
  }

  @Override
  public List<RegistrationRecord> findBySession(String sessionId) {
    return filter(r -> r.sessionId().equals(sessionId));
  }

  @Override
  public List<RegistrationRecord> findByParticipant(String participantId) {
    return filter(r -> r.participantId().equals(participantId));
  }

  @Override
  public Map<String, Long> countBySession() {
    return records.values().stream().collect(Collectors.groupingBy(
        RegistrationRecord::sessionId, TreeMap::new, Collectors.counting()));
  }

  @Override
  public int count() {
    return records.size();
  }

  private List<RegistrationRecord> filter(Predicate<RegistrationRecord> condition) {
    return records.values().stream().filter(condition).toList();
  }
}
