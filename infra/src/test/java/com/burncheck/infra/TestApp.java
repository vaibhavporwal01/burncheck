package com.burncheck.infra;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import software.amazon.awscdk.App;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.assertions.Template;

/**
 * Builds the dev stage once for all tests, with the same feature flags as cdk.json so the templates
 * under test match what {@code cdk synth} produces. The account id is a dummy.
 */
final class TestApp {

  static final String ACCOUNT = "111111111111";
  static final StageConfig CONFIG = StageConfig.dev(ACCOUNT);

  private static BurnCheckApp.Stacks stacks;

  private TestApp() {}

  static synchronized BurnCheckApp.Stacks stacks() {
    if (stacks == null) {
      App app = App.Builder.create().context(cdkJsonContext()).build();
      stacks = BurnCheckApp.build(app, CONFIG);
    }
    return stacks;
  }

  static List<Stack> allStacks() {
    BurnCheckApp.Stacks all = stacks();
    return List.of(all.cicd(), all.ops(), all.data(), all.dsql(), all.scan(), all.app());
  }

  static Template template(Stack stack) {
    return Template.fromStack(stack);
  }

  private static Map<String, Object> cdkJsonContext() {
    try {
      Map<String, Object> cdkJson =
          new ObjectMapper().readValue(Path.of("cdk.json").toFile(), new TypeReference<>() {});
      @SuppressWarnings("unchecked")
      Map<String, Object> context = (Map<String, Object>) cdkJson.get("context");
      return context;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
