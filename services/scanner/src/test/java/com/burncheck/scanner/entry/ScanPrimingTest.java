package com.burncheck.scanner.entry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.scanner.adapters.aws.PrimingHttpClient;
import java.io.IOException;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import software.amazon.awssdk.http.SdkHttpRequest;

/**
 * Priming must warm the SDK without touching the network, a real credential or any account
 * (ScanPriming). Every URL connection the JDK makes, including the SDK's url-connection client and
 * java.net.http, asks the default ProxySelector first, so a recording selector that sees nothing
 * proves no connection was attempted.
 */
class ScanPrimingTest {

  private final List<URI> connections = new CopyOnWriteArrayList<>();
  private ProxySelector previous;

  @BeforeEach
  void recordEveryConnectionAttempt() {
    previous = ProxySelector.getDefault();
    ProxySelector.setDefault(
        new ProxySelector() {
          @Override
          public List<Proxy> select(URI uri) {
            connections.add(uri);
            return List.of(Proxy.NO_PROXY);
          }

          @Override
          public void connectFailed(URI uri, SocketAddress address, IOException e) {}
        });
  }

  @AfterEach
  void restore() {
    ProxySelector.setDefault(previous);
  }

  @Test
  void makesNoNetworkCallAtAll() {
    PrimingHttpClient http = ScanPriming.prime();

    assertEquals(List.of(), connections, "priming must not open any connection");
    assertTrue(http.requests().size() >= 20, "every collector ran: " + http.requests().size());
  }

  @Test
  void exercisesEveryServiceTheScanUses() {
    Set<String> hosts =
        ScanPriming.prime().requests().stream()
            .map(SdkHttpRequest::host)
            .collect(Collectors.toSet());

    for (String expected :
        List.of(
            "ec2.us-east-1.amazonaws.com",
            "ec2.ap-south-1.amazonaws.com",
            "iam.amazonaws.com",
            "rds.ap-south-1.amazonaws.com",
            "eks.ap-south-1.amazonaws.com",
            "logs.ap-south-1.amazonaws.com",
            "elasticache.ap-south-1.amazonaws.com",
            "elasticloadbalancing.ap-south-1.amazonaws.com",
            "api.sagemaker.ap-south-1.amazonaws.com",
            "es.ap-south-1.amazonaws.com",
            "aoss.ap-south-1.amazonaws.com",
            "budgets.amazonaws.com")) {
      assertTrue(hosts.contains(expected), expected + " not primed; saw " + hosts);
    }
  }

  @Test
  void signsOnlyWithTheDummyCredentialsAndNeverAnAccountOfOurs() {
    for (SdkHttpRequest request : ScanPriming.prime().requests()) {
      String authorization = request.firstMatchingHeader("Authorization").orElse("");
      assertTrue(
          authorization.contains("Credential=ASIAPRIMING000000000/"),
          request.host() + " signed with something else");
      assertEquals(
          "priming",
          request.firstMatchingHeader("X-Amz-Security-Token").orElse(""),
          request.host());
    }
  }

  /** Control: the recorder does see a real attempt (loopback, closed port, nothing leaves). */
  @Test
  void theDetectorSeesARealConnectionAttempt() throws Exception {
    java.net.HttpURLConnection connection =
        (java.net.HttpURLConnection) URI.create("http://127.0.0.1:9/").toURL().openConnection();
    connection.setConnectTimeout(500);
    try {
      connection.connect();
    } catch (IOException expected) {
      // Refused: port 9 is closed.
    } finally {
      connection.disconnect();
    }
    assertEquals(1, connections.size(), "the recorder must see URL connections");
  }

  @Test
  void runsAgainWithoutFailing() {
    ScanPriming.prime();
    ScanPriming.prime();
    assertEquals(List.of(), connections);
  }

  @Test
  void primesInASnapStartInit() {
    Optional<PrimingHttpClient> http =
        ScanPriming.primeIfSnapStart(Map.of("AWS_LAMBDA_INITIALIZATION_TYPE", "snap-start"));

    assertTrue(http.isPresent(), "a SnapStart init must prime");
    assertTrue(http.get().requests().size() >= 20, "every collector ran");
    assertEquals(List.of(), connections);
  }

  /** On-demand init is capped at 10 s and priming costs about 5.5 s on dev (DECISIONS #74). */
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"on-demand", "provisioned-concurrency", "SNAP-START", ""})
  void skipsEveryOtherInit(String initType) {
    Map<String, String> environment = new HashMap<>();
    if (initType != null) {
      environment.put("AWS_LAMBDA_INITIALIZATION_TYPE", initType);
    }

    assertEquals(Optional.empty(), ScanPriming.primeIfSnapStart(environment));
    assertEquals(List.of(), connections);
  }
}
