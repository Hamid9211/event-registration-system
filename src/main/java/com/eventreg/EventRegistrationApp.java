package com.eventreg;

import com.eventreg.model.RegistrationRequest;
import com.eventreg.model.RegistrationResult;
import com.eventreg.model.RegistrationStatus;
import com.eventreg.participant.InMemoryParticipantDirectory;
import com.eventreg.processing.ProcessingListener;
import com.eventreg.processing.RegistrationProcessor;
import com.eventreg.processing.RequestProducer;
import com.eventreg.records.InMemoryRecordRepository;
import com.eventreg.records.RecordExporter;
import com.eventreg.records.RecordRepository;
import com.eventreg.registration.RegistrationHandler;
import com.eventreg.registration.RegistrationService;
import com.eventreg.session.ConferenceSession;
import com.eventreg.session.SessionManager;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Demonstrates the Event Registration System: four producers (registration channels) submit
 * requests at the same time; a pool of consumer threads processes them; session capacity is
 * protected by locks; records are generated and exported.
 *
 * <p>Run: {@code mvn compile exec:java} or
 * {@code java -jar target/event-registration-1.0-SNAPSHOT.jar}
 */
public final class EventRegistrationApp {

  static final int CONSUMERS = 4;
  static final int QUEUE_CAPACITY = 32;
  static final int REQUESTS_PER_PRODUCER = 60;
  static final long WORK_MILLIS = 5;
  static final String[] CHANNELS = {"web-portal", "mobile-app", "help-desk", "partner-api"};
  private static final int PROGRESS_LINES = 16;

  private EventRegistrationApp() {
  }

  /**
   * Runs the demonstration.
   *
   * @param args ignored
   * @throws Exception if the CSV cannot be written or the run is interrupted
   */
  public static void main(String[] args) throws Exception {
    run(Path.of("output", "registration-records.csv"));
  }

  static RecordRepository run(Path csv) throws IOException, InterruptedException {
    SessionManager sessions = createSessions();
    heading("1. CONFERENCE SESSIONS (session management module)");
    for (ConferenceSession s : sessions.all()) {
      System.out.printf("  %-3s %-26s capacity %3d%n", s.getId(), s.getTitle(), s.getCapacity());
    }

    Map<String, List<RegistrationRequest>> byChannel = generateRequests(42L);
    int total = byChannel.values().stream().mapToInt(List::size).sum();
    heading("2. INCOMING REQUESTS (" + total + " from " + CHANNELS.length
        + " producers at the same time)");
    byChannel.forEach((channel, list) ->
        System.out.printf("  producer %-12s %3d requests%n", channel, list.size()));

    RecordRepository records = new InMemoryRecordRepository();
    RegistrationService service =
        new RegistrationService(new InMemoryParticipantDirectory(), sessions, records);
    heading("3. CONCURRENT PROCESSING (BlockingQueue capacity " + QUEUE_CAPACITY + ", "
        + CONSUMERS + " consumer threads, CompletableFuture per request)");
    long start = System.nanoTime();
    AtomicInteger shown = new AtomicInteger();
    ProcessingListener progress = r -> {
      if (shown.incrementAndGet() <= PROGRESS_LINES) {
        System.out.printf("  [+%4d ms] %-10s %s %-3s %-19s %s%n",
            (System.nanoTime() - start) / 1_000_000, r.processedBy(), r.requestId(),
            r.sessionId(), r.status(), r.message());
      }
    };
    List<RegistrationResult> results;
    Map<String, Integer> perConsumer;
    int peakQueue;
    ExecutorService producerPool = Executors.newFixedThreadPool(CHANNELS.length);
    ExecutorService notifierPool = Executors.newSingleThreadExecutor();
    AtomicInteger emailsSent = new AtomicInteger();
    try (RegistrationProcessor processor = new RegistrationProcessor(
        withWork(service), CONSUMERS, QUEUE_CAPACITY, progress)) {
      // each producer runs asynchronously and returns the futures of its requests
      List<CompletableFuture<List<CompletableFuture<RegistrationResult>>>> producers =
          byChannel.entrySet().stream()
              .map(e -> CompletableFuture.supplyAsync(
                  new RequestProducer(e.getKey(), e.getValue(), processor), producerPool))
              .toList();
      List<CompletableFuture<RegistrationResult>> all = producers.stream()
          .flatMap(p -> p.join().stream()).toList();
      // asynchronous follow-up: confirmation e-mail for every confirmed registration
      List<CompletableFuture<Void>> mails = all.stream()
          .map(f -> f.thenAcceptAsync(r -> {
            if (r.isConfirmed()) {
              emailsSent.incrementAndGet();
            }
          }, notifierPool))
          .toList();
      results = all.stream().map(CompletableFuture::join).toList();
      CompletableFuture.allOf(mails.toArray(new CompletableFuture<?>[0])).join();
      peakQueue = processor.peakQueueSize();
    } finally {
      producerPool.shutdown();
      notifierPool.shutdown();
    }
    long elapsed = (System.nanoTime() - start) / 1_000_000;
    perConsumer = results.stream().collect(Collectors.groupingBy(
        RegistrationResult::processedBy, TreeMap::new, Collectors.summingInt(r -> 1)));
    System.out.printf("  ... %d more results%n", results.size() - PROGRESS_LINES);
    System.out.printf("  %d requests processed in %d ms; peak queue size %d%n", results.size(),
        elapsed, peakQueue);
    System.out.println("  Requests per consumer thread: " + perConsumer);
    System.out.println("  Confirmation e-mails sent asynchronously: " + emailsSent.get());

    heading("4. RESULTS AND SESSION CAPACITY CHECK");
    Map<RegistrationStatus, Long> byStatus = results.stream().collect(Collectors.groupingBy(
        RegistrationResult::status, () -> new EnumMap<>(RegistrationStatus.class),
        Collectors.counting()));
    System.out.println("  Results by status: " + byStatus);
    for (ConferenceSession s : sessions.all()) {
      System.out.printf("  %-3s %-26s %3d / %3d seats  %s%n", s.getId(), s.getTitle(),
          s.registeredCount(), s.getCapacity(),
          s.registeredCount() <= s.getCapacity() ? "OK (capacity not exceeded)" : "OVERBOOKED");
    }

    heading("5. REGISTRATION RECORDS (records module)");
    System.out.printf("  %d records created; per session %s%n", records.count(),
        records.countBySession());
    records.findAll().stream().limit(5).forEach(r -> System.out.printf(
        "  %s %s %-22s %-3s %s%n", r.recordId(), r.participantId(), r.email(), r.sessionId(),
        r.processedBy()));
    new RecordExporter().exportCsv(records.findAll(), csv);
    System.out.println("  All records exported to " + csv);

    heading("6. WHY THE LOCK IS NEEDED (200 threads, 20 seats)");
    System.out.println("  Without lock (check-then-act race): " + raceUnsafe(200, 20)
        + " seats sold");
    System.out.println("  With ReentrantLock (ConferenceSession): " + raceSafe(200, 20)
        + " seats sold");

    heading("7. THROUGHPUT: 1 CONSUMER vs " + CONSUMERS + " CONSUMERS (same "
        + total + " requests, " + WORK_MILLIS + " ms work each)");
    long one = timeRun(1, byChannel);
    long many = timeRun(CONSUMERS, byChannel);
    System.out.printf("  1 consumer:  %5d ms%n  %d consumers: %5d ms%n  Speed-up:    %.1fx%n",
        one, CONSUMERS, many, (double) one / many);
    return records;
  }

  static SessionManager createSessions() {
    SessionManager sessions = new SessionManager();
    sessions.createSession("S1", "Opening Keynote", 60);
    sessions.createSession("S2", "AI and ML Workshop", 20);
    sessions.createSession("S3", "Cloud DevOps Lab", 15);
    sessions.createSession("S4", "Cyber Security Panel", 25);
    return sessions;
  }

  /**
   * Builds the requests for each channel. 80 participants, mostly valid, with some repeated
   * requests (duplicates), invalid e-mail addresses and an unknown session id.
   */
  static Map<String, List<RegistrationRequest>> generateRequests(long seed) {
    Random random = new Random(seed);
    String[] wanted = {"S1", "S1", "S2", "S2", "S3", "S4", "S4"};
    Map<String, List<RegistrationRequest>> byChannel = new TreeMap<>();
    int n = 0;
    for (String channel : CHANNELS) {
      List<RegistrationRequest> list = new ArrayList<>();
      for (int i = 0; i < REQUESTS_PER_PRODUCER; i++) {
        n++;
        int participant = 1 + random.nextInt(80);
        String email = "student" + participant + "@uni.edu";
        String session = wanted[random.nextInt(wanted.length)];
        if (n % 41 == 0) {
          email = "student" + participant + "-at-uni.edu";
        } else if (n % 53 == 0) {
          session = "S9";
        }
        list.add(new RegistrationRequest(String.format("Q%04d", n), "Student " + participant,
            email, session));
      }
      byChannel.put(channel, list);
    }
    return byChannel;
  }

  /** Adds a short delay per request, standing in for database and e-mail I/O. */
  static RegistrationHandler withWork(RegistrationHandler handler) {
    return request -> {
      try {
        Thread.sleep(WORK_MILLIS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      return handler.handle(request);
    };
  }

  private static long timeRun(int consumers, Map<String, List<RegistrationRequest>> byChannel) {
    RegistrationService service = new RegistrationService(new InMemoryParticipantDirectory(),
        createSessions(), new InMemoryRecordRepository());
    List<RegistrationRequest> all = byChannel.values().stream().flatMap(List::stream).toList();
    long start = System.nanoTime();
    try (RegistrationProcessor p = new RegistrationProcessor(withWork(service), consumers,
        QUEUE_CAPACITY, ProcessingListener.NONE)) {
      p.submitAll(all).join();
    }
    return (System.nanoTime() - start) / 1_000_000;
  }

  /**
   * Same rule without a lock. The counter itself is atomic, but "check" and "act" are two
   * separate steps, so many threads can see a free seat before any of them takes it.
   */
  private static int raceUnsafe(int threads, int seats) throws InterruptedException {
    AtomicInteger sold = new AtomicInteger();
    return race(threads, () -> {
      if (sold.get() < seats) {   // check
        pause();                  // e.g. writing to a database between check and act
        sold.incrementAndGet();   // act
      }
    }, sold::get);
  }

  private static void pause() {
    try {
      Thread.sleep(1);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private static int raceSafe(int threads, int seats) throws InterruptedException {
    ConferenceSession session = new ConferenceSession("SX", "Demo", seats);
    AtomicInteger next = new AtomicInteger();
    return race(threads, () -> session.reserve("P" + next.incrementAndGet()),
        session::registeredCount);
  }

  private static int race(int threads, Runnable attempt,
      java.util.function.IntSupplier result) throws InterruptedException {
    ExecutorService pool = Executors.newFixedThreadPool(32);
    CountDownLatch go = new CountDownLatch(1);
    CountDownLatch done = new CountDownLatch(threads);
    for (int i = 0; i < threads; i++) {
      pool.execute(() -> {
        try {
          go.await();
          attempt.run();
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        } finally {
          done.countDown();
        }
      });
    }
    go.countDown();
    done.await();
    pool.shutdown();
    return result.getAsInt();
  }

  private static void heading(String title) {
    System.out.println();
    System.out.println("=== " + title + " ===");
  }
}
