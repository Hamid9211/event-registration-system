package com.eventreg.registration;

import com.eventreg.model.Participant;
import com.eventreg.model.RegistrationRequest;
import com.eventreg.model.RegistrationResult;
import com.eventreg.model.RegistrationStatus;
import com.eventreg.participant.InvalidParticipantException;
import com.eventreg.participant.ParticipantDirectory;
import com.eventreg.records.RecordRepository;
import com.eventreg.records.RegistrationRecord;
import com.eventreg.session.ConferenceSession;
import com.eventreg.session.SessionCatalog;
import java.util.Objects;
import java.util.Optional;

/**
 * Coordinates the three modules for one request: participant registration, seat reservation in
 * session management, and creation of the registration record. It only uses the modules'
 * interfaces, so each module can be replaced or tested on its own (low coupling).
 */
public final class RegistrationService implements RegistrationHandler {

  private final ParticipantDirectory participants;
  private final SessionCatalog sessions;
  private final RecordRepository records;

  /**
   * Creates the service.
   *
   * @param participants participant registration module
   * @param sessions session management module
   * @param records registration records module
   */
  public RegistrationService(ParticipantDirectory participants, SessionCatalog sessions,
      RecordRepository records) {
    this.participants = Objects.requireNonNull(participants);
    this.sessions = Objects.requireNonNull(sessions);
    this.records = Objects.requireNonNull(records);
  }

  @Override
  public RegistrationResult handle(RegistrationRequest request) {
    String thread = Thread.currentThread().getName();
    Optional<ConferenceSession> session = sessions.find(request.sessionId());
    if (session.isEmpty()) {
      return result(request, null, RegistrationStatus.UNKNOWN_SESSION,
          "No session with id " + request.sessionId(), null, thread);
    }
    Participant participant;
    try {
      participant = participants.register(request.participantName(),
          request.participantEmail());
    } catch (InvalidParticipantException e) {
      return result(request, null, RegistrationStatus.INVALID_PARTICIPANT, e.getMessage(), null,
          thread);
    }
    ConferenceSession s = session.get();
    return switch (s.reserve(participant.id())) {
      case RESERVED -> confirm(request, participant, s, thread);
      case ALREADY_REGISTERED -> result(request, participant, RegistrationStatus.DUPLICATE,
          participant.email() + " is already registered for " + s.getId(), null, thread);
      case SESSION_FULL -> result(request, participant, RegistrationStatus.SESSION_FULL,
          s.getId() + " is full (" + s.getCapacity() + " seats)", null, thread);
    };
  }

  private RegistrationResult confirm(RegistrationRequest request, Participant participant,
      ConferenceSession session, String thread) {
    RegistrationRecord rec = records.create(participant, session.getId(), session.getTitle(),
        thread);
    return result(request, participant, RegistrationStatus.CONFIRMED,
        "Seat confirmed in " + session.getId(), rec.recordId(), thread);
  }

  private static RegistrationResult result(RegistrationRequest request, Participant participant,
      RegistrationStatus status, String message, String recordId, String thread) {
    return new RegistrationResult(request.requestId(),
        participant == null ? "" : participant.id(), request.sessionId(), status, message,
        recordId, thread);
  }
}
