package com.eventreg.registration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eventreg.model.RegistrationRequest;
import com.eventreg.model.RegistrationResult;
import com.eventreg.model.RegistrationStatus;
import com.eventreg.participant.InMemoryParticipantDirectory;
import com.eventreg.records.InMemoryRecordRepository;
import com.eventreg.records.RecordRepository;
import com.eventreg.session.SessionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Valid, duplicate and capacity-limit registrations through the whole service. */
class RegistrationServiceTest {

  private SessionManager sessions;
  private RecordRepository records;
  private RegistrationService service;

  @BeforeEach
  void setUp() {
    sessions = new SessionManager();
    sessions.createSession("S1", "Opening Keynote", 2);
    sessions.createSession("S2", "AI Workshop", 1);
    records = new InMemoryRecordRepository();
    service = new RegistrationService(new InMemoryParticipantDirectory(), sessions, records);
  }

  private RegistrationResult register(String id, String email, String session) {
    return service.handle(new RegistrationRequest(id, "Name " + id, email, session));
  }

  @Test
  @DisplayName("Valid registration is CONFIRMED and a record is created")
  void validRegistration() {
    RegistrationResult r = register("Q1", "ali@uni.edu", "S1");
    assertEquals(RegistrationStatus.CONFIRMED, r.status());
    assertEquals("P0001", r.participantId());
    assertEquals("R00001", r.recordId());
    assertEquals(1, records.count());
    assertEquals("Opening Keynote", records.findAll().get(0).sessionTitle());
  }

  @Test
  @DisplayName("Duplicate registration (same e-mail, any case) is DUPLICATE and creates no record")
  void duplicateRegistration() {
    register("Q1", "ali@uni.edu", "S1");
    RegistrationResult second = register("Q2", "ALI@uni.edu", "S1");
    assertEquals(RegistrationStatus.DUPLICATE, second.status());
    assertTrue(second.recordId().isEmpty());
    assertEquals(1, records.count());
    assertEquals(1, sessions.find("S1").orElseThrow().registeredCount());
  }

  @Test
  @DisplayName("Same participant may register for different sessions")
  void multipleSessions() {
    assertEquals(RegistrationStatus.CONFIRMED, register("Q1", "ali@uni.edu", "S1").status());
    assertEquals(RegistrationStatus.CONFIRMED, register("Q2", "ali@uni.edu", "S2").status());
    assertEquals(2, records.findByParticipant("P0001").size());
  }

  @Test
  @DisplayName("Capacity limit: the request after the last seat is SESSION_FULL")
  void capacityLimit() {
    assertTrue(register("Q1", "a@uni.edu", "S1").isConfirmed());
    assertTrue(register("Q2", "b@uni.edu", "S1").isConfirmed());
    RegistrationResult third = register("Q3", "c@uni.edu", "S1");
    assertEquals(RegistrationStatus.SESSION_FULL, third.status());
    assertEquals(2, records.findBySession("S1").size());
  }

  @Test
  @DisplayName("Unknown session and invalid participant are rejected without records")
  void rejectedRequests() {
    assertEquals(RegistrationStatus.UNKNOWN_SESSION,
        register("Q1", "a@uni.edu", "S9").status());
    assertEquals(RegistrationStatus.INVALID_PARTICIPANT,
        register("Q2", "not-an-email", "S1").status());
    assertEquals(0, records.count());
  }
}
