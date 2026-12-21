package com.eventreg.processing;

import com.eventreg.model.RegistrationResult;

/** Observer notified on the consumer thread after each request has been processed. */
@FunctionalInterface
public interface ProcessingListener {

  /** Listener that ignores all events. */
  ProcessingListener NONE = result -> { };

  /**
   * Called after a request has been processed.
   *
   * @param result the outcome
   */
  void onProcessed(RegistrationResult result);
}
