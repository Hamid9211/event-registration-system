package com.eventreg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eventreg.records.RecordRepository;
import com.eventreg.records.RegistrationRecord;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs the whole application: producers, queue, consumers, sessions, records, CSV export. */
class EventRegistrationAppIntegrationTest {

  @Test
  @DisplayName("End to end: capacities respected, no duplicate seats, records exported")
  void endToEnd(@TempDir Path dir) throws Exception {
    Path csv = dir.resolve("records.csv");
    RecordRepository records = EventRegistrationApp.run(csv);

    Map<String, Long> perSession = records.countBySession();
    assertTrue(perSession.get("S1") <= 60);
    assertEquals(20L, perSession.get("S2"));
    assertEquals(15L, perSession.get("S3"));
    assertEquals(25L, perSession.get("S4"));

    List<RegistrationRecord> all = records.findAll();
    Set<String> seats = all.stream().map(r -> r.participantId() + "/" + r.sessionId())
        .collect(Collectors.toSet());
    assertEquals(all.size(), seats.size(), "a participant holds at most one seat per session");
    assertTrue(all.stream().map(RegistrationRecord::processedBy).distinct().count() > 1,
        "records were created by more than one consumer thread");
    assertEquals(all.size() + 1, Files.readAllLines(csv).size());
  }
}
