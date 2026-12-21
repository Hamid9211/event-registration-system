package com.eventreg.processing;

import com.eventreg.model.RegistrationRequest;
import com.eventreg.model.RegistrationResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Producer: one source of incoming requests (for example one registration desk or web server).
 * It feeds its requests into the shared {@link RegistrationProcessor} queue.
 */
public final class RequestProducer
    implements Supplier<List<CompletableFuture<RegistrationResult>>> {

  private final String name;
  private final List<RegistrationRequest> requests;
  private final RegistrationProcessor processor;

  /**
   * Creates a producer.
   *
   * @param name producer name, used in the demo output
   * @param requests requests this producer will submit
   * @param processor shared processor (the queue)
   */
  public RequestProducer(String name, List<RegistrationRequest> requests,
      RegistrationProcessor processor) {
    this.name = Objects.requireNonNull(name);
    this.requests = List.copyOf(requests);
    this.processor = Objects.requireNonNull(processor);
  }

  /** Submits every request and returns their futures without waiting for the results. */
  @Override
  public List<CompletableFuture<RegistrationResult>> get() {
    List<CompletableFuture<RegistrationResult>> futures = new ArrayList<>(requests.size());
    for (RegistrationRequest r : requests) {
      futures.add(processor.submit(r));
    }
    return futures;
  }

  public String getName() {
    return name;
  }

  public int size() {
    return requests.size();
  }
}
