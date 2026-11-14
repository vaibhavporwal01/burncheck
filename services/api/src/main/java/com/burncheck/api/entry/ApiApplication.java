package com.burncheck.api.entry;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * The Spring Boot API. It has no routes yet: api/openapi.yaml is implemented in prompt 11, so every
 * request gets a 404 problem response until then.
 */
@SpringBootApplication(scanBasePackages = "com.burncheck.api")
public class ApiApplication {

  public static void main(String[] args) {
    SpringApplication.run(ApiApplication.class, args);
  }
}
