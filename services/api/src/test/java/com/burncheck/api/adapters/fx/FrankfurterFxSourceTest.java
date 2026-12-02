package com.burncheck.api.adapters.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.burncheck.api.application.port.FxUnavailableException;
import com.burncheck.api.domain.fx.FxQuote;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.Authenticator;
import java.net.CookieHandler;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import org.junit.jupiter.api.Test;

class FrankfurterFxSourceTest {

  /** The response captured from the live API on 2026-12-02. */
  private static final String LIVE =
      "{\"amount\":1.0,\"base\":\"USD\",\"date\":\"2026-12-02\",\"rates\":{\"INR\":92.99}}";

  @Test
  void parsesTheLiveShapeExactly() {
    assertEquals(
        new FxQuote(new BigDecimal("92.99"), LocalDate.of(2026, 12, 2)),
        FrankfurterFxSource.parse(LIVE));
  }

  @Test
  void refusesAnyOtherShape() {
    for (String body :
        new String[] {
          "not json",
          "[]",
          "{\"base\":\"EUR\",\"date\":\"2026-12-02\",\"rates\":{\"INR\":92.99}}",
          "{\"base\":\"USD\",\"date\":\"2026-12-02\",\"rates\":{\"INR\":\"92.99\"}}",
          "{\"base\":\"USD\",\"date\":\"2026-12-02\",\"rates\":{\"INR\":92.99,\"EUR\":0.86}}",
          "{\"base\":\"USD\",\"date\":\"yesterday\",\"rates\":{\"INR\":92.99}}",
          "{\"base\":\"USD\",\"date\":\"2026-12-02\",\"rates\":{\"INR\":0.0107}}",
        }) {
      assertThrows(FxUnavailableException.class, () -> FrankfurterFxSource.parse(body), body);
    }
  }

  @Test
  void anErrorMessageNeverQuotesTheResponse() {
    FxUnavailableException e =
        assertThrows(
            FxUnavailableException.class,
            () -> FrankfurterFxSource.parse("{\"base\":\"<script>\"}"));
    assertEquals("unexpected shape", e.getMessage());
  }

  @Test
  void onlyHttpsIsAllowed() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new FrankfurterFxSource(new StubHttp(200, LIVE), URI.create("http://x.test/")));
  }

  @Test
  void fetchesThroughTheClient() {
    assertEquals(new BigDecimal("92.99"), source(new StubHttp(200, LIVE)).latest().rate());
  }

  @Test
  void aNonOkStatusOrATimeoutIsUnavailable() {
    assertThrows(FxUnavailableException.class, () -> source(new StubHttp(503, "busy")).latest());
    assertThrows(
        FxUnavailableException.class,
        () -> source(new StubHttp(new HttpTimeoutException("t"))).latest());
  }

  @Test
  void aBodyOverFourKilobytesIsRefused() {
    String big = "{\"pad\":\"" + "x".repeat(FrankfurterFxSource.MAX_BODY_BYTES) + "\"}";
    FxUnavailableException e =
        assertThrows(FxUnavailableException.class, () -> source(new StubHttp(200, big)).latest());
    assertEquals("body over 4096 bytes", e.getMessage());
  }

  private static FrankfurterFxSource source(HttpClient http) {
    return new FrankfurterFxSource(http, FrankfurterFxSource.DEFAULT_URL);
  }

  /** An HttpClient that answers every request with one canned response, or throws. */
  private static final class StubHttp extends HttpClient {
    private final int status;
    private final String body;
    private final IOException failure;

    StubHttp(int status, String body) {
      this.status = status;
      this.body = body;
      this.failure = null;
    }

    StubHttp(IOException failure) {
      this.status = 0;
      this.body = "";
      this.failure = failure;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler)
        throws IOException {
      if (failure != null) {
        throw failure;
      }
      assertEquals(Optional.of(FrankfurterFxSource.TIMEOUT), request.timeout());
      InputStream in = new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8));
      return (HttpResponse<T>) new Response(status, in, request);
    }

    @Override
    public <T> CompletableFuture<HttpResponse<T>> sendAsync(
        HttpRequest r, HttpResponse.BodyHandler<T> h) {
      throw new UnsupportedOperationException();
    }

    @Override
    public <T> CompletableFuture<HttpResponse<T>> sendAsync(
        HttpRequest r, HttpResponse.BodyHandler<T> h, HttpResponse.PushPromiseHandler<T> p) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Optional<CookieHandler> cookieHandler() {
      return Optional.empty();
    }

    @Override
    public Optional<Duration> connectTimeout() {
      return Optional.empty();
    }

    @Override
    public Redirect followRedirects() {
      return Redirect.NEVER;
    }

    @Override
    public Optional<ProxySelector> proxy() {
      return Optional.empty();
    }

    @Override
    public SSLContext sslContext() {
      return null;
    }

    @Override
    public SSLParameters sslParameters() {
      return null;
    }

    @Override
    public Optional<Authenticator> authenticator() {
      return Optional.empty();
    }

    @Override
    public Version version() {
      return Version.HTTP_1_1;
    }

    @Override
    public Optional<Executor> executor() {
      return Optional.empty();
    }
  }

  private record Response(int statusCode, InputStream body, HttpRequest request)
      implements HttpResponse<InputStream> {
    @Override
    public Optional<HttpResponse<InputStream>> previousResponse() {
      return Optional.empty();
    }

    @Override
    public HttpHeaders headers() {
      return HttpHeaders.of(Map.of(), (a, b) -> true);
    }

    @Override
    public Optional<SSLSession> sslSession() {
      return Optional.empty();
    }

    @Override
    public URI uri() {
      return request.uri();
    }

    @Override
    public HttpClient.Version version() {
      return HttpClient.Version.HTTP_1_1;
    }
  }
}
