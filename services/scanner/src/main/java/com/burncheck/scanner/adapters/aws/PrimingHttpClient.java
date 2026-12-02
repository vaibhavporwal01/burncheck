package com.burncheck.scanner.adapters.aws;

import java.io.InputStream;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.http.ExecutableHttpRequest;
import software.amazon.awssdk.http.HttpExecuteRequest;
import software.amazon.awssdk.http.HttpExecuteResponse;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.SdkHttpRequest;
import software.amazon.awssdk.http.SdkHttpResponse;

/**
 * An in-memory HTTP client for SnapStart priming: it answers every request with an empty 200 and
 * never opens a socket, resolves a name or reads a credential. Requests are recorded so tests can
 * see what priming exercised.
 */
public final class PrimingHttpClient implements SdkHttpClient {

  private final List<SdkHttpRequest> requests = new CopyOnWriteArrayList<>();

  @Override
  public ExecutableHttpRequest prepareRequest(HttpExecuteRequest request) {
    requests.add(request.httpRequest());
    return new ExecutableHttpRequest() {
      @Override
      public HttpExecuteResponse call() {
        return HttpExecuteResponse.builder()
            .response(
                SdkHttpResponse.builder().statusCode(200).putHeader("Content-Length", "0").build())
            .responseBody(AbortableInputStream.create(InputStream.nullInputStream()))
            .build();
      }

      @Override
      public void abort() {}
    };
  }

  /** Every request priming made, in order. */
  public List<SdkHttpRequest> requests() {
    return List.copyOf(requests);
  }

  @Override
  public String clientName() {
    return "priming";
  }

  @Override
  public void close() {}
}
