package com.eventreg.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Feature developed with Red-Green-Refactor: a participant can hold at most one seat in a
 * session. These tests were written first, before the production code existed.
 */
class DuplicateRegistrationTest {

  @Test
  @DisplayName("Registering the same participant twice gives ALREADY_REGISTERED")
  void secondRegistrationIsDuplicate() {
    ConferenceSession s = new ConferenceSession("S1", "Keynote", 5);
    assertEquals(ReservationOutcome.RESERVED, s.reserve("P0001"));
    assertEquals(ReservationOutcome.ALREADY_REGISTERED, s.reserve("P0001"));
    assertEquals(1, s.registeredCount());
    assertTrue(s.isAttending("P0001"));
    assertFalse(s.isAttending("P0002"));
  }

  @Test
  @DisplayName("A duplicate request does not use up a seat")
  void duplicateDoesNotConsumeSeat() {
    ConferenceSession s = new ConferenceSession("S1", "Keynote", 2);
    s.reserve("P0001");
    assertEquals(ReservationOutcome.ALREADY_REGISTERED, s.reserve("P0001"));
    assertEquals(ReservationOutcome.RESERVED, s.reserve("P0002"));
    assertEquals(List.of("P0001", "P0002"), s.attendees());
  }

  @Test
  @DisplayName("In a full session an existing attendee is told ALREADY_REGISTERED, not FULL")
  void duplicateReportedBeforeFull() {
    ConferenceSession s = new ConferenceSession("S1", "Panel", 1);
    s.reserve("P0001");
    assertEquals(ReservationOutcome.ALREADY_REGISTERED, s.reserve("P0001"));
    assertEquals(ReservationOutcome.SESSION_FULL, s.reserve("P0002"));
  }

  @Test
  @DisplayName("20 simultaneous requests from one participant: exactly one seat")
  void concurrentDuplicates() throws Exception {
    ConferenceSession s = new ConferenceSession("S1", "Workshop", 10);
    ExecutorService pool = Executors.newFixedThreadPool(8);
    CountDownLatch go = new CountDownLatch(1);
    List<Future<ReservationOutcome>> results = new ArrayList<>();
    for (int i = 0; i < 20; i++) {
      results.add(pool.submit(() -> {
        go.await();
        return s.reserve("P0007");
      }));
    }
    go.countDown();
    int reserved = 0;
    for (Future<ReservationOutcome> f : results) {
      if (f.get(5, TimeUnit.SECONDS) == ReservationOutcome.RESERVED) {
        reserved++;
      }
    }
    pool.shutdown();
    assertEquals(1, reserved);
    assertEquals(1, s.registeredCount());
  }
}
