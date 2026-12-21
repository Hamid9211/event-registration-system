package com.eventreg.session;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

/**
 * One conference session with a fixed number of seats.
 *
 * <p>Many registration threads may try to take the last seat at the same moment. The check
 * "is there a free seat?" and the update "take the seat" must therefore happen as one atomic
 * step. A {@link ReentrantLock} guards both, so the capacity can never be exceeded.
 */
public final class ConferenceSession {

  private final String id;
  private final String title;
  private final int capacity;
  private final ReentrantLock lock = new ReentrantLock(true);
  /** Participant ids in registration order. Guarded by {@link #lock}. */
  private final Set<String> attendees = new LinkedHashSet<>();

  /**
   * Creates a session.
   *
   * @param id session id, e.g. {@code S1}
   * @param title session title
   * @param capacity number of seats, at least 1
   */
  public ConferenceSession(String id, String title, int capacity) {
    if (id == null || id.isBlank()) {
      throw new IllegalArgumentException("Session id is required");
    }
    if (capacity < 1) {
      throw new IllegalArgumentException("Session capacity must be at least 1");
    }
    this.id = id;
    this.title = Objects.requireNonNull(title, "title");
    this.capacity = capacity;
  }

  /**
   * Tries to reserve a seat for the participant. Thread-safe.
   *
   * <p>Rules, checked in this order while holding the lock:
   * <ol>
   *   <li>a participant who already has a seat gets {@link ReservationOutcome#ALREADY_REGISTERED}
   *       (a duplicate never uses up a second seat);</li>
   *   <li>if no seat is free the result is {@link ReservationOutcome#SESSION_FULL};</li>
   *   <li>otherwise a seat is taken: {@link ReservationOutcome#RESERVED}.</li>
   * </ol>
   *
   * @param participantId participant to register
   * @return the outcome of the reservation
   */
  public ReservationOutcome reserve(String participantId) {
    Objects.requireNonNull(participantId, "participantId");
    lock.lock();
    try {
      return reserveWhileLocked(participantId);
    } finally {
      lock.unlock();
    }
  }

  /** The reservation rules; the caller must hold {@link #lock}. */
  private ReservationOutcome reserveWhileLocked(String participantId) {
    if (attendees.contains(participantId)) {
      return ReservationOutcome.ALREADY_REGISTERED;
    }
    if (!hasFreeSeat()) {
      return ReservationOutcome.SESSION_FULL;
    }
    attendees.add(participantId);
    return ReservationOutcome.RESERVED;
  }

  private boolean hasFreeSeat() {
    return attendees.size() < capacity;
  }

  /**
   * Whether the participant has a seat in this session.
   *
   * @param participantId participant id
   * @return {@code true} if registered
   */
  public boolean isAttending(String participantId) {
    lock.lock();
    try {
      return attendees.contains(participantId);
    } finally {
      lock.unlock();
    }
  }

  /** Number of seats taken. */
  public int registeredCount() {
    lock.lock();
    try {
      return attendees.size();
    } finally {
      lock.unlock();
    }
  }

  /** Number of free seats. */
  public int remainingSeats() {
    return capacity - registeredCount();
  }

  /** Copy of the registered participant ids, in registration order. */
  public List<String> attendees() {
    lock.lock();
    try {
      return List.copyOf(new ArrayList<>(attendees));
    } finally {
      lock.unlock();
    }
  }

  public String getId() {
    return id;
  }

  public String getTitle() {
    return title;
  }

  public int getCapacity() {
    return capacity;
  }

  @Override
  public String toString() {
    return id + " '" + title + "' " + registeredCount() + "/" + capacity;
  }
}
