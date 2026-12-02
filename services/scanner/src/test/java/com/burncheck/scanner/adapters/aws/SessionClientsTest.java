package com.burncheck.scanner.adapters.aws;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.http.ExecutableHttpRequest;
import software.amazon.awssdk.http.HttpExecuteRequest;
import software.amazon.awssdk.http.SdkHttpClient;

/**
 * One scan builds each service and region's client once and sends every call through the session's
 * single HTTP client (DECISIONS #52), so connections to the same endpoint are reused within a scan.
 */
class SessionClientsTest {

  private final RecordingHttpClient http = new RecordingHttpClient();
  private final SessionClients clients =
      new SessionClients(
          AwsSessionCredentials.create("AKIDEXAMPLE", "secret", "token"), "111122223333", http);

  @AfterEach
  void close() {
    clients.close();
  }

  @Test
  void theSameServiceAndRegionReturnsTheSameClient() {
    assertSame(clients.ec2("ap-south-1"), clients.ec2("ap-south-1"));
    assertSame(clients.rds("eu-west-1"), clients.rds("eu-west-1"));
    assertSame(clients.iam(), clients.iam());
    assertSame(clients.budgets(), clients.budgets());
  }

  @Test
  void anotherRegionOrServiceGetsItsOwnClient() {
    assertNotSame(clients.ec2("ap-south-1"), clients.ec2("us-east-1"));
    assertNotSame(clients.cloudWatch("us-east-1"), clients.logs("us-east-1"));
  }

  @Test
  void parallelFirstUseStillBuildsOneClient() throws Exception {
    List<Object> seen = new CopyOnWriteArrayList<>();
    try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
      for (int i = 0; i < 32; i++) {
        executor.submit(() -> seen.add(clients.ec2("ap-south-1")));
      }
    }
    assertEquals(32, seen.size());
    assertEquals(1, seen.stream().distinct().count());
  }

  @Test
  void everyServiceAndRegionSendsThroughTheOneHttpClient() {
    assertThrows(IllegalStateException.class, () -> clients.ec2("ap-south-1").describeRegions());
    assertThrows(
        IllegalStateException.class, () -> clients.rds("ap-south-1").describeDBInstances());
    assertThrows(IllegalStateException.class, () -> clients.ec2("us-east-1").describeRegions());

    assertEquals(
        List.of(
            "ec2.ap-south-1.amazonaws.com",
            "rds.ap-south-1.amazonaws.com",
            "ec2.us-east-1.amazonaws.com"),
        http.hosts.stream().distinct().toList());
  }

  @Test
  void closingTheSessionClosesTheHttpClientOnce() {
    clients.ec2("ap-south-1");
    clients.iam();
    clients.close();
    assertEquals(1, http.closes.get());
  }

  /** Records each request's host and refuses it, so no call leaves the test. */
  private static final class RecordingHttpClient implements SdkHttpClient {
    final List<String> hosts = new CopyOnWriteArrayList<>();
    final AtomicInteger closes = new AtomicInteger();

    @Override
    public ExecutableHttpRequest prepareRequest(HttpExecuteRequest request) {
      hosts.add(request.httpRequest().host());
      throw new IllegalStateException("no network in tests");
    }

    @Override
    public void close() {
      closes.incrementAndGet();
    }
  }
}
