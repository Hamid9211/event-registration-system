package com.eventreg.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SessionManagerTest {

  private final SessionManager manager = new SessionManager();

  @Test
  @DisplayName("Created sessions can be found and are listed by id")
  void createAndFind() {
    manager.createSession("S2", "Cloud Workshop", 20);
    manager.createSession("S1", "Opening Keynote", 100);
    assertEquals("Cloud Workshop", manager.find("S2").orElseThrow().getTitle());
    assertEquals("S1", manager.all().get(0).getId());
    assertEquals(2, manager.all().size());
  }

  @Test
  @DisplayName("Unknown or null session id gives an empty result")
  void unknownSession() {
    assertTrue(manager.find("S9").isEmpty());
    assertTrue(manager.find(null).isEmpty());
  }

  @Test
  @DisplayName("Session ids must be unique")
  void duplicateSessionId() {
    manager.createSession("S1", "Keynote", 10);
    assertThrows(IllegalArgumentException.class,
        () -> manager.createSession("S1", "Another", 5));
  }
}
