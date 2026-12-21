package com.eventreg.processing;

import com.eventreg.model.RegistrationRequest;
import com.eventreg.model.RegistrationResult;
import com.eventreg.model.RegistrationStatus;
import com.eventreg.registration.RegistrationHandler;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Producer-consumer engine for registration requests.
 *
 * <ul>
 *   <li><b>Producers</b> (any thread) call {@link #submit}. The request is put into a bounded
 *       {@link BlockingQueue}; when the queue is full the producer waits (back-pressure).</li>
 *   <li><b>Consumers</b> are a fixed pool of threads from an {@link ExecutorService}. Each one
 *       repeatedly takes a request from the queue and processes it.</li>
 *   <li>Every request gets a {@link CompletableFuture}, so callers continue immediately and
 *       react to the result asynchronously.</li>
 * </ul>
 */
public final class RegistrationProcessor implements AutoCloseable {

  /** Marker that tells a consumer to stop. */
  private static final Task POISON_PILL = new Task(null, null);

  private final RegistrationHandler handler;
  private final ProcessingListener listener;
  private final BlockingQueue<Task> queue;
  private final ExecutorService consumers;
  private final int consumerCount;
  private final AtomicBoolean closed = new AtomicBoolean();
  private final AtomicInteger processed = new AtomicInteger();
  private final AtomicInteger peakQueueSize = new AtomicInteger();

  /** A queued request together with the future that will receive its result. */
  private record Task(RegistrationRequest request, CompletableFuture<RegistrationResult> future) {
  }

  /**
   * Creates the processor and starts the consumer threads.
   *
   * @param handler processes one request
   * @param consumerCount number of consumer threads, at least 1
   * @param queueCapacity size of the bounded request queue, at least 1
   * @param listener progress observer
   */
  public RegistrationProcessor(RegistrationHandler handler, int consumerCount, int queueCapacity,
      ProcessingListener listener) {
    if (consumerCount < 1 || queueCapacity < 1) {
      throw new IllegalArgumentException("consumerCount and queueCapacity must be at least 1");
    }
    this.handler = Objects.requireNonNull(handler);
    this.listener = Objects.requireNonNull(listener);
    this.consumerCount = consumerCount;
    this.queue = new ArrayBlockingQueue<>(queueCapacity);
    this.consumers = Executors.newFixedThreadPool(consumerCount,
        new NamedThreadFactory("consumer"));
    for (int i = 0; i < consumerCount; i++) {
      consumers.execute(this::consume);
    }
  }

  /**
   * Producer side: queues a request. Blocks while the queue is full.
   *
   * @param request request to process
   * @return future completed by a consumer thread with the result
   * @throws IllegalStateException if the processor has been closed
   */
  public CompletableFuture<RegistrationResult> submit(RegistrationRequest request) {
    Objects.requireNonNull(request, "request");
    if (closed.get()) {
      throw new IllegalStateException("Processor is closed");
    }
    CompletableFuture<RegistrationResult> future = new CompletableFuture<>();
    try {
      queue.put(new Task(request, future));
      peakQueueSize.accumulateAndGet(queue.size(), Math::max);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      future.completeExceptionally(e);
    }
    return future;
  }

  /**
   * Queues all requests and returns one future for all results, in input order.
   *
   * @param requests requests to process
   * @return future of all results
   */
  public CompletableFuture<List<RegistrationResult>> submitAll(
      List<RegistrationRequest> requests) {
    List<CompletableFuture<RegistrationResult>> futures =
        requests.stream().map(this::submit).toList();
    return CompletableFuture.allOf(futures.toArray(new CompletableFuture<?>[0]))
        .thenApply(done -> futures.stream().map(CompletableFuture::join).toList());
  }

  /** Consumer loop run by every pool thread. */
  private void consume() {
    try {
      while (true) {
        Task task = queue.take();
        if (task == POISON_PILL) {
          return;
        }
        RegistrationResult result = process(task.request());
        processed.incrementAndGet();
        task.future().complete(result);
        listener.onProcessed(result);
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  /** Processes one request; an unexpected error becomes a FAILED result for that request only. */
  private RegistrationResult process(RegistrationRequest request) {
    try {
      return handler.handle(request);
    } catch (RuntimeException e) {
      return new RegistrationResult(request.requestId(), "", request.sessionId(),
          RegistrationStatus.FAILED, "Processing error: " + e.getMessage(), "",
          Thread.currentThread().getName());
    }
  }

  /** Number of requests processed so far. */
  public int processedCount() {
    return processed.get();
  }

  /** Largest number of requests that were waiting in the queue at the same time. */
  public int peakQueueSize() {
    return peakQueueSize.get();
  }

  public int consumerCount() {
    return consumerCount;
  }

  /**
   * Stops accepting requests, lets the consumers finish everything already queued (the poison
   * pills are queued behind it), then shuts the pool down.
   */
  @Override
  public void close() {
    if (!closed.compareAndSet(false, true)) {
      return;
    }
    try {
      for (int i = 0; i < consumerCount; i++) {
        queue.put(POISON_PILL);
      }
      consumers.shutdown();
      if (!consumers.awaitTermination(30, TimeUnit.SECONDS)) {
        consumers.shutdownNow();
      }
    } catch (InterruptedException e) {
      consumers.shutdownNow();
      Thread.currentThread().interrupt();
    }
  }

  /** Whether the consumer pool has terminated. */
  public boolean isTerminated() {
    return consumers.isTerminated();
  }
}
