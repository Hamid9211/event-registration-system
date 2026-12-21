package com.eventreg.records;

import com.eventreg.model.Participant;
import java.util.List;
import java.util.Map;

/** Registration records module: creates, stores and queries registration records. */
public interface RecordRepository {

  /**
   * Creates and stores a record for a confirmed registration. Thread-safe.
   *
   * @param participant registered participant
   * @param sessionId session id
   * @param sessionTitle session title
   * @param processedBy worker thread name
   * @return the stored record
   */
  RegistrationRecord create(Participant participant, String sessionId, String sessionTitle,
      String processedBy);

  /** All records, ordered by record id. */
  List<RegistrationRecord> findAll();

  /**
   * Records of one session.
   *
   * @param sessionId session id
   * @return records ordered by record id
   */
  List<RegistrationRecord> findBySession(String sessionId);

  /**
   * Records of one participant.
   *
   * @param participantId participant id
   * @return records ordered by record id
   */
  List<RegistrationRecord> findByParticipant(String participantId);

  /** Number of records per session id, sorted by session id. */
  Map<String, Long> countBySession();

  /** Number of records. */
  int count();
}
