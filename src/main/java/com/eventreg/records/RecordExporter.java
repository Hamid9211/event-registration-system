package com.eventreg.records;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Writes registration records as CSV. */
public final class RecordExporter {

  /** CSV header line. */
  public static final String HEADER =
      "record_id,participant_id,participant_name,email,session_id,session_title,"
          + "registered_at,processed_by";

  /**
   * Converts records to CSV text.
   *
   * @param records records to export
   * @return CSV with a header line
   */
  public String toCsv(List<RegistrationRecord> records) {
    StringBuilder sb = new StringBuilder(HEADER).append(System.lineSeparator());
    for (RegistrationRecord r : records) {
      sb.append(String.join(",", r.recordId(), r.participantId(), escape(r.participantName()),
          escape(r.email()), r.sessionId(), escape(r.sessionTitle()),
          r.registeredAt().toString(), escape(r.processedBy())))
          .append(System.lineSeparator());
    }
    return sb.toString();
  }

  /**
   * Writes records to a CSV file, creating parent folders.
   *
   * @param records records to export
   * @param file target file
   * @throws IOException if the file cannot be written
   */
  public void exportCsv(List<RegistrationRecord> records, Path file) throws IOException {
    Path parent = file.toAbsolutePath().getParent();
    if (parent != null) {
      Files.createDirectories(parent);
    }
    Files.writeString(file, toCsv(records), StandardCharsets.UTF_8);
  }

  /** Quotes a value that contains a comma, quote or line break (RFC 4180). */
  static String escape(String value) {
    if (value == null) {
      return "";
    }
    if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
      return "\"" + value.replace("\"", "\"\"") + "\"";
    }
    return value;
  }
}
