package com.burncheck.api.adapters.fx;

import com.burncheck.api.application.port.FxSource;
import com.burncheck.api.application.port.FxUnavailableException;
import com.burncheck.api.domain.fx.FxQuote;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Objects;

/**
 * The ECB reference rate from Frankfurter ({@code GET /v1/latest?base=USD&symbols=INR}), a free API
 * with no key. HTTPS only, no redirects, a 5-second timeout and a 4 KB body cap; the body must be
 * exactly the expected shape. Nothing about the user or the account is sent.
 */
public final class FrankfurterFxSource implements FxSource {

  public static final URI DEFAULT_URL =
      URI.create("https://api.frankfurter.dev/v1/latest?base=USD&symbols=INR");

  static final Duration TIMEOUT = Duration.ofSeconds(5);
  static final int MAX_BODY_BYTES = 4096;

  private static final ObjectMapper JSON =
      new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

  private final HttpClient http;
  private final URI url;

  public FrankfurterFxSource(HttpClient http, URI url) {
    this.http = Objects.requireNonNull(http);
    this.url = Objects.requireNonNull(url);
    if (!"https".equals(url.getScheme())) {
      throw new IllegalArgumentException("the FX source must be HTTPS");
    }
  }

  /** The production client: no redirects, a short connect timeout. */
  public static HttpClient defaultClient() {
    return HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NEVER)
        .connectTimeout(TIMEOUT)
        .build();
  }

  @Override
  public FxQuote latest() {
    HttpRequest request =
        HttpRequest.newBuilder(url)
            .timeout(TIMEOUT)
            .header("Accept", "application/json")
            .header("User-Agent", "burncheck-fx")
            .GET()
            .build();
    HttpResponse<InputStream> response;
    try {
      response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
    } catch (IOException e) {
      throw new FxUnavailableException("fetch failed (" + e.getClass().getSimpleName() + ")");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new FxUnavailableException("fetch interrupted");
    }
    if (response.statusCode() != 200) {
      drain(response);
      throw new FxUnavailableException("HTTP " + response.statusCode());
    }
    return parse(read(response));
  }

  static FxQuote parse(String body) {
    JsonNode root;
    try {
      root = JSON.readTree(body);
    } catch (JsonProcessingException e) {
      throw new FxUnavailableException("not JSON");
    }
    if (root == null
        || !root.isObject()
        || !"USD".equals(root.path("base").asText(null))
        || !root.path("date").isTextual()
        || !root.path("rates").isObject()
        || root.path("rates").size() != 1
        || !root.path("rates").path("INR").isNumber()) {
      throw new FxUnavailableException("unexpected shape");
    }
    BigDecimal rate = root.path("rates").path("INR").decimalValue();
    LocalDate date;
    try {
      date = LocalDate.parse(root.path("date").asText());
    } catch (DateTimeParseException e) {
      throw new FxUnavailableException("bad date");
    }
    try {
      return new FxQuote(rate.stripTrailingZeros(), date);
    } catch (IllegalArgumentException e) {
      throw new FxUnavailableException("rate out of range");
    }
  }

  private static String read(HttpResponse<InputStream> response) {
    try (InputStream in = response.body()) {
      byte[] bytes = in.readNBytes(MAX_BODY_BYTES + 1);
      if (bytes.length > MAX_BODY_BYTES) {
        throw new FxUnavailableException("body over " + MAX_BODY_BYTES + " bytes");
      }
      return new String(bytes, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new FxUnavailableException("read failed (" + e.getClass().getSimpleName() + ")");
    }
  }

  private static void drain(HttpResponse<InputStream> response) {
    try (InputStream in = response.body()) {
      in.readNBytes(MAX_BODY_BYTES);
    } catch (IOException ignored) {
      // The status already says what went wrong.
    }
  }
}
