package com.eventreg.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConferenceSessionTest {

  @Test
  @DisplayName("Seats are given until the capacity is reached, then SESSION_FULL")
  void capacityLimit() {
    ConferenceSession s = new ConferenceSession("S1", "Keynote", 3);
    assertEquals(ReservationOutcome.RESERVED, s.reserve("P0001"));
    assertEquals(ReservationOutcome.RESERVED, s.reserve("P0002"));
    assertEquals(ReservationOutcome.RESERVED, s.reserve("P0003"));
    assertEquals(ReservationOutcome.SESSION_FULL, s.reserve("P0004"));
    assertEquals(3, s.registeredCount());
    assertEquals(0, s.remainingSeats());
    assertEquals(List.of("P0001", "P0002", "P0003"), s.attendees());
  }

  @Test
  @DisplayName("Boundary: capacity 1 accepts exactly one participant")
  void capacityOne() {
    ConferenceSession s = new ConferenceSession("S2", "Panel", 1);
    assertEquals(ReservationOutcome.RESERVED, s.reserve("P0001"));
    assertEquals(ReservationOutcome.SESSION_FULL, s.reserve("P0002"));
  }

  @ParameterizedTest(name = "capacity {0} is rejected")
  @ValueSource(ints = {0, -1})
  @DisplayName("Invalid capacity is rejected")
  void invalidCapacity(int capacity) {
    assertThrows(IllegalArgumentException.class,
        () -> new ConferenceSession("S3", "Workshop", capacity));
  }

  @RepeatedTest(5)
  @DisplayName("100 threads racing for 10 seats: exactly 10 succeed, never more")
  void concurrentReservationsNeverExceedCapacity() throws Exception {
    int capacity = 10;
    int requests = 100;
    ConferenceSession s = new ConferenceSession("S4", "AI Workshop", capacity);
    ExecutorService pool = Executors.newFixedThreadPool(16);
    CountDownLatch startGate = new CountDownLatch(1);
    List<Future<ReservationOutcome>> futures = new ArrayList<>();
    for (int i = 0; i < requests; i++) {
      String participant = String.format("P%04d", i);
      futures.add(pool.submit(() -> {
        startGate.await();             // release all threads at the same moment
        return s.reserve(participant);
      }));
    }
    startGate.countDown();
    int reserved = 0;
    int full = 0;
    for (Future<ReservationOutcome> f : futures) {
      if (f.get(5, TimeUnit.SECONDS) == ReservationOutcome.RESERVED) {
        reserved++;
      } else {
        full++;
      }
    }
    pool.shutdown();
    assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
    assertEquals(capacity, reserved);
    assertEquals(requests - capacity, full);
    assertEquals(capacity, s.registeredCount());
  }
}
