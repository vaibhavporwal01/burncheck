package com.burncheck.infra.stacks;

import com.burncheck.infra.StageConfig;
import com.burncheck.infra.constructs.ServiceFunction;
import com.burncheck.store.Tables;
import java.util.List;
import java.util.Map;
import software.amazon.awscdk.ArnComponents;
import software.amazon.awscdk.Duration;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.TimeZone;
import software.amazon.awscdk.aws_apigatewayv2_integrations.HttpLambdaIntegration;
import software.amazon.awscdk.aws_apigatewayv2_integrations.WebSocketLambdaIntegration;
import software.amazon.awscdk.services.apigatewayv2.AddRoutesOptions;
import software.amazon.awscdk.services.apigatewayv2.CorsHttpMethod;
import software.amazon.awscdk.services.apigatewayv2.CorsPreflightOptions;
import software.amazon.awscdk.services.apigatewayv2.HttpApi;
import software.amazon.awscdk.services.apigatewayv2.HttpMethod;
import software.amazon.awscdk.services.apigatewayv2.HttpStage;
import software.amazon.awscdk.services.apigatewayv2.ThrottleSettings;
import software.amazon.awscdk.services.apigatewayv2.WebSocketApi;
import software.amazon.awscdk.services.apigatewayv2.WebSocketRouteOptions;
import software.amazon.awscdk.services.apigatewayv2.WebSocketStage;
import software.amazon.awscdk.services.cloudwatch.Alarm;
import software.amazon.awscdk.services.cloudwatch.ComparisonOperator;
import software.amazon.awscdk.services.cloudwatch.MetricOptions;
import software.amazon.awscdk.services.cloudwatch.TreatMissingData;
import software.amazon.awscdk.services.cloudwatch.actions.SnsAction;
import software.amazon.awscdk.services.iam.Effect;
import software.amazon.awscdk.services.iam.PolicyStatement;
import software.amazon.awscdk.services.lambda.EventInvokeConfigOptions;
import software.amazon.awscdk.services.scheduler.CronOptionsWithTimezone;
import software.amazon.awscdk.services.scheduler.Schedule;
import software.amazon.awscdk.services.scheduler.ScheduleExpression;
import software.amazon.awscdk.services.scheduler.targets.LambdaInvoke;
import software.amazon.awscdk.services.sns.ITopic;
import software.constructs.Construct;

/**
 * The API (HTTP and WebSocket), the AI service, the notifier and the daily FX job.
 *
 * <p>Secrets are SSM Parameter Store SecureString values that are created by hand, never by CDK
 * (CloudFormation cannot create SecureString, and a value in a template would be a leak). This
 * stack only fixes their names and lets one Lambda read each. Lambdas fetch them at runtime, so no
 * secret is ever in an environment variable.
 */
public final class AppStack extends Stack {

  /** Path under /burncheck/&lt;stage&gt;/ of the Groq API key (SecureString, created by hand). */
  public static final String GROQ_API_KEY_PATH = "groq/api-key";

  /** Path of the Firebase service account JSON used for FCM (SecureString, created by hand). */
  public static final String FIREBASE_SERVICE_ACCOUNT_PATH = "firebase/service-account";

  private static final ThrottleSettings THROTTLE =
      ThrottleSettings.builder().rateLimit(20).burstLimit(40).build();

  private final ServiceFunction api;
  private final ServiceFunction webSocket;
  private final ServiceFunction ai;
  private final ServiceFunction notifier;
  private final ServiceFunction fx;
  private final HttpApi httpApi;
  private final WebSocketApi webSocketApi;

  public AppStack(
      Construct scope, String id, StackProps props, StageConfig config, ITopic alertsTopic) {
    super(scope, id, props);
    Map<String, String> stageOnly = Map.of("STAGE", config.stage());

    this.api =
        new ServiceFunction(
            this,
            "Api",
            new ServiceFunction.Props(
                config,
                "api",
                "api",
                "com.burncheck.api.entry.lambda.HttpApiHandler::handleRequest",
                1024,
                Duration.seconds(29),
                null,
                stageOnly));

    // Same package as the API, different handler: it needs none of Spring to refuse a connection.
    this.webSocket =
        new ServiceFunction(
            this,
            "WebSocket",
            new ServiceFunction.Props(
                config,
                "ws",
                "api",
                "com.burncheck.api.entry.lambda.WebSocketHandler::handleRequest",
                512,
                Duration.seconds(10),
                null,
                stageOnly));

    this.ai =
        new ServiceFunction(
            this,
            "Ai",
            new ServiceFunction.Props(
                config,
                "ai",
                "ai",
                "com.burncheck.ai.entry.AiHandler::handleRequest",
                1024,
                Duration.seconds(60),
                null,
                Map.of(
                    "STAGE", config.stage(),
                    "GROQ_API_KEY_PARAMETER", config.parameterName(GROQ_API_KEY_PATH))));
    allowReadingSecret(ai, "ReadGroqApiKey", config, GROQ_API_KEY_PATH);

    this.notifier =
        new ServiceFunction(
            this,
            "Notifier",
            new ServiceFunction.Props(
                config,
                "notifier",
                "notifier",
                "com.burncheck.notifier.entry.NotifierHandler::handleRequest",
                512,
                Duration.seconds(30),
                null,
                Map.of(
                    "STAGE",
                    config.stage(),
                    "FIREBASE_SERVICE_ACCOUNT_PARAMETER",
                    config.parameterName(FIREBASE_SERVICE_ACCOUNT_PATH))));
    allowReadingSecret(
        notifier, "ReadFirebaseServiceAccount", config, FIREBASE_SERVICE_ACCOUNT_PATH);

    this.fx = fxJob(config, alertsTopic);

    this.httpApi =
        HttpApi.Builder.create(this, "HttpApi")
            .apiName(config.name("http"))
            .description("BurnCheck REST API (api/openapi.yaml)")
            .createDefaultStage(false)
            .corsPreflight(
                CorsPreflightOptions.builder()
                    .allowOrigins(List.of(config.webOrigin()))
                    .allowMethods(
                        List.of(
                            CorsHttpMethod.GET,
                            CorsHttpMethod.POST,
                            CorsHttpMethod.PATCH,
                            CorsHttpMethod.DELETE))
                    .allowHeaders(
                        List.of(
                            "authorization",
                            "content-type",
                            "idempotency-key",
                            "x-firebase-appcheck"))
                    .maxAge(Duration.hours(1))
                    .build())
            .build();
    // Only /v1/* reaches the Lambda (the contract's server URL). Spring does auth and routing.
    httpApi.addRoutes(
        AddRoutesOptions.builder()
            .path("/v1/{proxy+}")
            .methods(List.of(HttpMethod.ANY))
            .integration(new HttpLambdaIntegration("ApiIntegration", api.alias()))
            .build());
    HttpStage.Builder.create(this, "HttpDefaultStage")
        .httpApi(httpApi)
        .stageName("$default")
        .autoDeploy(true)
        .throttle(THROTTLE)
        .build();

    this.webSocketApi =
        WebSocketApi.Builder.create(this, "WebSocketApi")
            .apiName(config.name("ws"))
            .description("BurnCheck scan progress (server to client only in v1)")
            .connectRouteOptions(webSocketRoute("Connect"))
            .disconnectRouteOptions(webSocketRoute("Disconnect"))
            .defaultRouteOptions(webSocketRoute("Default"))
            .build();
    WebSocketStage.Builder.create(this, "WebSocketStage")
        .webSocketApi(webSocketApi)
        .stageName(config.stage())
        .autoDeploy(true)
        .throttle(THROTTLE)
        .build();
  }

  /**
   * The daily FX job: fetches the ECB USD to INR rate from Frankfurter and caches it on the
   * reference table, keeping the last good rate when a day fails (DECISIONS #69). Its own role can
   * read and write that one table and nothing else.
   */
  private ServiceFunction fxJob(StageConfig config, ITopic alertsTopic) {
    ServiceFunction job =
        new ServiceFunction(
            this,
            "Fx",
            new ServiceFunction.Props(
                config,
                "fx",
                "api",
                "com.burncheck.api.entry.lambda.FxJobHandler::handleRequest",
                512,
                Duration.seconds(30),
                null,
                Map.of(
                    "STAGE", config.stage(),
                    "REFERENCE_TABLE", Tables.REFERENCE.tableName(config.prefix()))));
    job.role()
        .addToPolicy(
            PolicyStatement.Builder.create()
                .sid("CacheFxRate")
                .effect(Effect.ALLOW)
                .actions(List.of("dynamodb:GetItem", "dynamodb:PutItem", "dynamodb:UpdateItem"))
                .resources(
                    List.of(
                        formatArn(
                            ArnComponents.builder()
                                .service("dynamodb")
                                .resource("table")
                                .resourceName(Tables.REFERENCE.tableName(config.prefix()))
                                .build())))
                .build());
    job.alias()
        .configureAsyncInvoke(
            EventInvokeConfigOptions.builder()
                .retryAttempts(2)
                .maxEventAge(Duration.hours(2))
                .build());

    // The ECB publishes around 16:00 CET; Frankfurter has it well before 16:30 UTC.
    Schedule.Builder.create(this, "FxDaily")
        .scheduleName(config.name("fx-daily"))
        .description("Refresh the cached USD to INR reference rate.")
        .schedule(
            ScheduleExpression.cron(
                CronOptionsWithTimezone.builder()
                    .hour("16")
                    .minute("30")
                    .timeZone(TimeZone.ETC_UTC)
                    .build()))
        .target(LambdaInvoke.Builder.create(job.alias()).retryAttempts(2).build())
        .build();

    Alarm.Builder.create(this, "FxJobFailed")
        .alarmName(config.name("fx-job-failed"))
        .alarmDescription(
            "The FX job failed: clients see the last good USD to INR rate, marked stale.")
        .metric(
            job.function().metricErrors(MetricOptions.builder().period(Duration.hours(1)).build()))
        .threshold(0)
        .comparisonOperator(ComparisonOperator.GREATER_THAN_THRESHOLD)
        .evaluationPeriods(1)
        .treatMissingData(TreatMissingData.NOT_BREACHING)
        .build()
        .addAlarmAction(new SnsAction(alertsTopic));
    return job;
  }

  public ServiceFunction fx() {
    return fx;
  }

  private WebSocketRouteOptions webSocketRoute(String name) {
    return WebSocketRouteOptions.builder()
        .integration(new WebSocketLambdaIntegration(name + "Integration", webSocket.alias()))
        .build();
  }

  /** Lets one function read one named parameter. No wildcard, no path prefix. */
  private void allowReadingSecret(
      ServiceFunction function, String sid, StageConfig config, String path) {
    function
        .role()
        .addToPolicy(
            PolicyStatement.Builder.create()
                .sid(sid)
                .effect(Effect.ALLOW)
                .actions(List.of("ssm:GetParameter"))
                .resources(
                    List.of(
                        formatArn(
                            ArnComponents.builder()
                                .service("ssm")
                                .resource("parameter")
                                .resourceName(config.parameterName(path).substring(1))
                                .build())))
                .build());
  }

  public ServiceFunction api() {
    return api;
  }

  public ServiceFunction webSocket() {
    return webSocket;
  }

  public ServiceFunction ai() {
    return ai;
  }

  public ServiceFunction notifier() {
    return notifier;
  }

  public HttpApi httpApi() {
    return httpApi;
  }

  public WebSocketApi webSocketApi() {
    return webSocketApi;
  }
}
