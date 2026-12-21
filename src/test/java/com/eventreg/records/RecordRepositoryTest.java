package com.eventreg.records;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eventreg.model.Participant;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecordRepositoryTest {

  private static final Instant NOW = Instant.parse("2026-12-21T09:00:00Z");
  private final RecordRepository repo =
      new InMemoryRecordRepository(Clock.fixed(NOW, ZoneOffset.UTC));
  private final Participant ali = new Participant("P0001", "Ali Raza", "ali@uni.edu");
  private final Participant sara = new Participant("P0002", "Sara, Khan", "sara@uni.edu");

  @Test
  @DisplayName("Records get sequential ids and keep the registration details")
  void createsRecords() {
    RegistrationRecord r1 = repo.create(ali, "S1", "Keynote", "worker-1");
    RegistrationRecord r2 = repo.create(sara, "S2", "AI Workshop", "worker-2");
    assertEquals("R00001", r1.recordId());
    assertEquals("R00002", r2.recordId());
    assertEquals(NOW, r1.registeredAt());
    assertEquals("ali@uni.edu", r1.email());
    assertEquals(List.of(r1, r2), repo.findAll());
  }

  @Test
  @DisplayName("Records can be queried by session and by participant")
  void queries() {
    repo.create(ali, "S1", "Keynote", "w");
    repo.create(ali, "S2", "AI Workshop", "w");
    repo.create(sara, "S1", "Keynote", "w");
    assertEquals(2, repo.findBySession("S1").size());
    assertEquals(2, repo.findByParticipant("P0001").size());
    assertEquals(Map.of("S1", 2L, "S2", 1L), repo.countBySession());
    assertTrue(repo.findBySession("S9").isEmpty());
  }

  @Test
  @DisplayName("CSV export has a header and quotes values containing commas")
  void csvExport(@TempDir Path dir) throws Exception {
    repo.create(sara, "S1", "Keynote", "worker-1");
    Path file = dir.resolve("out/records.csv");
    new RecordExporter().exportCsv(repo.findAll(), file);
    List<String> lines = Files.readAllLines(file);
    assertEquals(RecordExporter.HEADER, lines.get(0));
    assertEquals("R00001,P0002,\"Sara, Khan\",sara@uni.edu,S1,Keynote,"
        + "2026-12-21T09:00:00Z,worker-1", lines.get(1));
  }

  @Test
  @DisplayName("1000 records created from 8 threads all get unique ids")
  void concurrentCreation() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(8);
    for (int i = 0; i < 1000; i++) {
      pool.submit(() -> repo.create(ali, "S1", "Keynote", Thread.currentThread().getName()));
    }
    pool.shutdown();
    assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
    Set<String> ids = repo.findAll().stream().map(RegistrationRecord::recordId)
        .collect(Collectors.toSet());
    assertEquals(1000, repo.count());
    assertEquals(1000, ids.size());
  }
}
