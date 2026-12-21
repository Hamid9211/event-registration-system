package com.eventreg.participant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eventreg.model.Participant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ParticipantDirectoryTest {

  private final ParticipantDirectory directory = new InMemoryParticipantDirectory();

  @Test
  @DisplayName("Valid participant is registered with a generated id and normalised e-mail")
  void registersValidParticipant() {
    Participant p = directory.register("  Ayesha Khan ", " Ayesha.Khan@Uni.EDU ");
    assertEquals("P0001", p.id());
    assertEquals("Ayesha Khan", p.name());
    assertEquals("ayesha.khan@uni.edu", p.email());
    assertEquals(1, directory.count());
  }

  @Test
  @DisplayName("Same e-mail (any case) returns the existing participant, not a duplicate")
  void sameEmailIsSameParticipant() {
    Participant first = directory.register("Ali Raza", "ali@uni.edu");
    Participant again = directory.register("Ali Raza", "ALI@uni.edu");
    assertSame(first, again);
    assertEquals(1, directory.count());
    assertTrue(directory.findByEmail(" Ali@Uni.edu").isPresent());
  }

  @ParameterizedTest(name = "[{index}] name=''{0}'' email=''{1}''")
  @CsvSource({
      "'', ali@uni.edu",
      "'   ', ali@uni.edu",
      "Ali, ''",
      "Ali, ali.uni.edu",
      "Ali, ali@uni",
      "Ali, ali @uni.edu"
  })
  @DisplayName("Invalid name or e-mail is rejected")
  void rejectsInvalidDetails(String name, String email) {
    assertThrows(InvalidParticipantException.class, () -> directory.register(name, email));
    assertEquals(0, directory.count());
  }

  @Test
  @DisplayName("Name longer than the limit is rejected (boundary 60/61)")
  void nameLengthBoundary() {
    directory.register("a".repeat(ParticipantValidator.MAX_NAME_LENGTH), "a@uni.edu");
    assertThrows(InvalidParticipantException.class,
        () -> directory.register("b".repeat(ParticipantValidator.MAX_NAME_LENGTH + 1),
            "b@uni.edu"));
  }

  @Test
  @DisplayName("Concurrent registration of the same person creates one participant")
  void concurrentSameEmail() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(8);
    try {
      List<Callable<Participant>> tasks = IntStream.range(0, 50)
          .<Callable<Participant>>mapToObj(i -> () -> directory.register("Sara", "sara@uni.edu"))
          .toList();
      Set<String> ids = ConcurrentHashMap.newKeySet();
      for (var f : pool.invokeAll(tasks)) {
        ids.add(f.get().id());
      }
      assertEquals(Set.of("P0001"), ids);
      assertEquals(1, directory.count());
    } finally {
      pool.shutdown();
    }
  }
}
