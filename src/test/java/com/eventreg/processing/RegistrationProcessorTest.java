package com.eventreg.processing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eventreg.model.RegistrationRequest;
import com.eventreg.model.RegistrationResult;
import com.eventreg.model.RegistrationStatus;
import com.eventreg.participant.InMemoryParticipantDirectory;
import com.eventreg.records.InMemoryRecordRepository;
import com.eventreg.records.RecordRepository;
import com.eventreg.registration.RegistrationHandler;
import com.eventreg.registration.RegistrationService;
import com.eventreg.session.ConferenceSession;
import com.eventreg.session.SessionManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/** Producer-consumer processing with ExecutorService, BlockingQueue and CompletableFuture. */
class RegistrationProcessorTest {

  private static RegistrationRequest request(int i, String email, String session) {
    return new RegistrationRequest(String.format("Q%04d", i), "Participant " + i, email, session);
  }

  @Test
  @DisplayName("submitAll: every request is processed and results keep the input order")
  void resultsInOrder() {
    List<RegistrationRequest> input = new ArrayList<>();
    for (int i = 0; i < 50; i++) {
      input.add(request(i, "p" + i + "@uni.edu", "S1"));
    }
    RegistrationHandler echo = r -> new RegistrationResult(r.requestId(), "", r.sessionId(),
        RegistrationStatus.CONFIRMED, "ok", "", Thread.currentThread().getName());
    try (RegistrationProcessor p = new RegistrationProcessor(echo, 4, 8, ProcessingListener.NONE)) {
      List<RegistrationResult> results = p.submitAll(input).join();
      assertEquals(50, results.size());
      for (int i = 0; i < 50; i++) {
        assertEquals(input.get(i).requestId(), results.get(i).requestId());
      }
      assertTrue(results.stream().allMatch(r -> r.processedBy().startsWith("consumer-")));
      assertEquals(50, p.processedCount());
    }
  }

  @RepeatedTest(3)
  @DisplayName("4 producers, 4 consumers, 400 requests: no session ever exceeds its capacity")
  void capacityNeverExceededUnderLoad() throws Exception {
    SessionManager sessions = new SessionManager();
    sessions.createSession("S1", "Keynote", 40);
    sessions.createSession("S2", "AI Workshop", 15);
    sessions.createSession("S3", "Security Panel", 25);
    RecordRepository records = new InMemoryRecordRepository();
    RegistrationService service =
        new RegistrationService(new InMemoryParticipantDirectory(), sessions, records);

    List<List<RegistrationRequest>> perProducer = new ArrayList<>();
    for (int p = 0; p < 4; p++) {
      List<RegistrationRequest> list = new ArrayList<>();
      for (int i = 0; i < 100; i++) {
        int n = p * 100 + i;
        list.add(request(n, "p" + n + "@uni.edu", "S" + (1 + n % 3)));
      }
      perProducer.add(list);
    }

    ExecutorService producerPool = Executors.newFixedThreadPool(4);
    List<RegistrationResult> results;
    try (RegistrationProcessor processor =
        new RegistrationProcessor(service, 4, 16, ProcessingListener.NONE)) {
      List<CompletableFuture<List<CompletableFuture<RegistrationResult>>>> produced =
          perProducer.stream()
              .map(list -> CompletableFuture.supplyAsync(
                  new RequestProducer("producer", list, processor), producerPool))
              .toList();
      results = produced.stream()
          .flatMap(f -> f.join().stream())
          .map(CompletableFuture::join)
          .toList();
    } finally {
      producerPool.shutdown();
    }

    assertEquals(400, results.size());
    Map<String, Long> confirmed = results.stream().filter(RegistrationResult::isConfirmed)
        .collect(Collectors.groupingBy(RegistrationResult::sessionId, Collectors.counting()));
    for (ConferenceSession s : sessions.all()) {
      assertEquals(s.getCapacity(), s.registeredCount(), s.getId());
      assertEquals(s.getCapacity(), confirmed.get(s.getId()), s.getId());
    }
    assertEquals(80, records.count());
    assertEquals(320, results.stream()
        .filter(r -> r.status() == RegistrationStatus.SESSION_FULL).count());
  }

  @Test
  @DisplayName("Same participant submitting 10 times at once gets exactly one seat")
  void concurrentDuplicates() {
    SessionManager sessions = new SessionManager();
    sessions.createSession("S1", "Keynote", 100);
    RecordRepository records = new InMemoryRecordRepository();
    RegistrationService service =
        new RegistrationService(new InMemoryParticipantDirectory(), sessions, records);
    List<RegistrationRequest> same = new ArrayList<>();
    for (int i = 0; i < 10; i++) {
      same.add(request(i, "sara@uni.edu", "S1"));
    }
    try (RegistrationProcessor p = new RegistrationProcessor(service, 4, 4, ProcessingListener.NONE)) {
      Map<RegistrationStatus, Long> byStatus = p.submitAll(same).join().stream()
          .collect(Collectors.groupingBy(RegistrationResult::status, Collectors.counting()));
      assertEquals(1L, byStatus.get(RegistrationStatus.CONFIRMED));
      assertEquals(9L, byStatus.get(RegistrationStatus.DUPLICATE));
    }
    assertEquals(1, records.count());
  }

  @Test
  @DisplayName("Several consumer threads really share the work")
  void workIsShared() {
    Set<String> threads = ConcurrentHashMap.newKeySet();
    RegistrationHandler slow = r -> {
      threads.add(Thread.currentThread().getName());
      try {
        Thread.sleep(20);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      return new RegistrationResult(r.requestId(), "", r.sessionId(),
          RegistrationStatus.CONFIRMED, "ok", "", Thread.currentThread().getName());
    };
    List<RegistrationRequest> input = new ArrayList<>();
    for (int i = 0; i < 20; i++) {
      input.add(request(i, "p" + i + "@uni.edu", "S1"));
    }
    long start = System.nanoTime();
    try (RegistrationProcessor p = new RegistrationProcessor(slow, 4, 20, ProcessingListener.NONE)) {
      p.submitAll(input).join();
    }
    long millis = (System.nanoTime() - start) / 1_000_000;
    assertEquals(4, threads.size());
    assertTrue(millis < 20 * 20, "4 consumers should be faster than one: " + millis + " ms");
  }

  @Test
  @DisplayName("A failing request becomes FAILED; the other requests still succeed")
  void failureIsolated() {
    Function<RegistrationRequest, RegistrationResult> ok = r -> new RegistrationResult(
        r.requestId(), "", r.sessionId(), RegistrationStatus.CONFIRMED, "ok", "", "");
    RegistrationHandler flaky = r -> {
      if (r.requestId().equals("Q0002")) {
        throw new IllegalStateException("database down");
      }
      return ok.apply(r);
    };
    try (RegistrationProcessor p = new RegistrationProcessor(flaky, 2, 4, ProcessingListener.NONE)) {
      List<RegistrationResult> results = p.submitAll(List.of(request(1, "a@uni.edu", "S1"),
          request(2, "b@uni.edu", "S1"), request(3, "c@uni.edu", "S1"))).join();
      assertEquals(RegistrationStatus.FAILED, results.get(1).status());
      assertTrue(results.get(1).message().contains("database down"));
      assertEquals(2, results.stream().filter(RegistrationResult::isConfirmed).count());
    }
  }

  @Test
  @DisplayName("close() finishes queued work, stops the consumers and refuses new requests")
  void lifecycle() throws Exception {
    RegistrationHandler echo = r -> new RegistrationResult(r.requestId(), "", r.sessionId(),
        RegistrationStatus.CONFIRMED, "ok", "", "");
    RegistrationProcessor p = new RegistrationProcessor(echo, 2, 50, ProcessingListener.NONE);
    List<CompletableFuture<RegistrationResult>> pending = new ArrayList<>();
    for (int i = 0; i < 30; i++) {
      pending.add(p.submit(request(i, "p" + i + "@uni.edu", "S1")));
    }
    p.close();
    assertTrue(p.isTerminated());
    for (CompletableFuture<RegistrationResult> f : pending) {
      assertTrue(f.get(1, TimeUnit.SECONDS).isConfirmed());
    }
    assertThrows(IllegalStateException.class, () -> p.submit(request(99, "x@uni.edu", "S1")));
    assertThrows(IllegalArgumentException.class,
        () -> new RegistrationProcessor(echo, 0, 1, ProcessingListener.NONE));
  }
}
