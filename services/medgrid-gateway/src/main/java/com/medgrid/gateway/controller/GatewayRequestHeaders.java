package com.medgrid.gateway.controller;

import java.util.function.Consumer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;

public final class GatewayRequestHeaders {
  private GatewayRequestHeaders() {}

  public static ServerHttpRequest mutate(
      ServerHttpRequest request, Consumer<HttpHeaders> headerMutation) {
    HttpHeaders headers = new HttpHeaders();
    headers.putAll(request.getHeaders());
    headerMutation.accept(headers);
    HttpHeaders readOnlyHeaders = HttpHeaders.readOnlyHttpHeaders(headers);
    return new ServerHttpRequestDecorator(request) {
      @Override
      public HttpHeaders getHeaders() {
        return readOnlyHeaders;
      }
    };
  }
}
