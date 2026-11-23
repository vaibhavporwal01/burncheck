package com.burncheck.infra.stacks;

import com.burncheck.infra.StageConfig;
import com.burncheck.infra.constructs.ServiceFunction;
import java.util.List;
import java.util.Map;
import software.amazon.awscdk.ArnComponents;
import software.amazon.awscdk.Duration;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.services.cloudwatch.Alarm;
import software.amazon.awscdk.services.cloudwatch.ComparisonOperator;
import software.amazon.awscdk.services.cloudwatch.TreatMissingData;
import software.amazon.awscdk.services.cloudwatch.actions.SnsAction;
import software.amazon.awscdk.services.iam.Effect;
import software.amazon.awscdk.services.iam.ManagedPolicy;
import software.amazon.awscdk.services.iam.PolicyStatement;
import software.amazon.awscdk.services.lambda.eventsources.SqsEventSource;
import software.amazon.awscdk.services.sns.ITopic;
import software.amazon.awscdk.services.sqs.DeadLetterQueue;
import software.amazon.awscdk.services.sqs.Queue;
import software.amazon.awscdk.services.sqs.QueueEncryption;
import software.amazon.awscdk.services.ssm.StringParameter;
import software.constructs.Construct;

/**
 * The scan pipeline: queue, dead-letter queue, the scanner Lambda and its role, and both kill
 * switches. This is the only stack with any access to student accounts (CLAUDE.md security rule 2).
 */
public final class ScanStack extends Stack {

  /** The only student-account roles the scanner may assume, in any account. */
  public static final String STUDENT_ROLE_PATTERN = "arn:aws:iam::*:role/BurnCheckReadOnly-*";

  /** Value of the soft kill switch while scanning is allowed. Anything else means stop. */
  public static final String KILL_SWITCH_OFF = "off";

  /** Scanner Lambda timeout. Lease, scan budget and queue visibility are derived from it. */
  static final int SCANNER_TIMEOUT_MINUTES = 10;

  private static final Duration SCANNER_TIMEOUT = Duration.minutes(SCANNER_TIMEOUT_MINUTES);

  /**
   * AWS guidance for SQS event sources: visibility timeout at least 6x the function timeout, so a
   * message whose batch is retried by Lambda is not redelivered to a second worker mid-scan.
   */
  static final int VISIBILITY_TIMEOUT_FACTOR = 6;

  private final Queue scanQueue;
  private final ServiceFunction scanner;

  public ScanStack(
      Construct scope, String id, StackProps props, StageConfig config, ITopic alertsTopic) {
    super(scope, id, props);

    Queue deadLetterQueue =
        Queue.Builder.create(this, "ScanDlq")
            .queueName(config.name("scan-dlq"))
            .retentionPeriod(Duration.days(14))
            .encryption(QueueEncryption.SQS_MANAGED)
            .enforceSsl(true)
            .build();

    this.scanQueue =
        Queue.Builder.create(this, "ScanQueue")
            .queueName(config.name("scan"))
            // At least 6x the scanner timeout (AWS guidance for Lambda event sources). A retried
            // message reappears after this long; the scan lease (timeout + 1 min) has expired by
            // then, so the redelivery can always take over from a crashed worker.
            .visibilityTimeout(
                Duration.minutes(SCANNER_TIMEOUT_MINUTES * VISIBILITY_TIMEOUT_FACTOR))
            .encryption(QueueEncryption.SQS_MANAGED)
            .enforceSsl(true)
            .deadLetterQueue(
                DeadLetterQueue.builder().queue(deadLetterQueue).maxReceiveCount(3).build())
            .build();

    Alarm.Builder.create(this, "ScanDlqNotEmpty")
        .alarmName(config.name("scan-dlq-not-empty"))
        .alarmDescription("A scan failed three times and is in the dead-letter queue.")
        .metric(deadLetterQueue.metricApproximateNumberOfMessagesVisible())
        .threshold(0)
        .comparisonOperator(ComparisonOperator.GREATER_THAN_THRESHOLD)
        .evaluationPeriods(1)
        .treatMissingData(TreatMissingData.NOT_BREACHING)
        .build()
        .addAlarmAction(new SnsAction(alertsTopic));

    // Soft kill switch. The scanner reads it before every AssumeRole and must stop on any value
    // other than "off", and also when the read fails. Flip it by hand:
    //   aws ssm put-parameter --name <this name> --value on --overwrite
    StringParameter softKillSwitch =
        StringParameter.Builder.create(this, "SoftKillSwitch")
            .parameterName(config.parameterName("kill-switch/scanner"))
            .stringValue(KILL_SWITCH_OFF)
            .description(
                "Soft kill switch. 'off' allows scans. Any other value stops every AssumeRole.")
            .build();

    // The role name is fixed and stage-specific because each student's trust policy names this
    // exact role ARN. Renaming it would cut every existing link.
    this.scanner =
        new ServiceFunction(
            this,
            "Scanner",
            new ServiceFunction.Props(
                config,
                "scanner",
                "scanner",
                "com.burncheck.scanner.entry.ScanQueueHandler::handleRequest",
                1024,
                SCANNER_TIMEOUT,
                config.name("scanner"),
                Map.of(
                    "STAGE", config.stage(),
                    "KILL_SWITCH_PARAMETER", softKillSwitch.getParameterName())));

    scanner
        .role()
        .addToPolicy(
            PolicyStatement.Builder.create()
                .sid("AssumeStudentReadOnlyRoles")
                .effect(Effect.ALLOW)
                .actions(List.of("sts:AssumeRole"))
                .resources(List.of(STUDENT_ROLE_PATTERN))
                .build());
    scanner
        .role()
        .addToPolicy(
            PolicyStatement.Builder.create()
                .sid("ReadSoftKillSwitch")
                .effect(Effect.ALLOW)
                .actions(List.of("ssm:GetParameter"))
                .resources(
                    List.of(
                        formatArn(
                            ArnComponents.builder()
                                .service("ssm")
                                .resource("parameter")
                                .resourceName(
                                    config.parameterName("kill-switch/scanner").substring(1))
                                .build())))
                .build());

    // maxConcurrency, not reserved concurrency: a new account may have only 10 concurrent
    // executions in total, and reserving any would take them away from the API.
    scanner
        .alias()
        .addEventSource(
            SqsEventSource.Builder.create(scanQueue)
                .batchSize(1)
                .maxConcurrency(config.scannerMaxConcurrency())
                .reportBatchItemFailures(true)
                .build());

    // Hard kill switch. Created attached to nothing; attaching it to the scanner role is a manual
    // runbook step that cuts every link at once. CDK must never attach it.
    ManagedPolicy.Builder.create(this, "HardKillSwitch")
        .managedPolicyName(config.name("scanner-hard-deny"))
        .description(
            "EMERGENCY ONLY. Attach to the scanner role by hand to deny everything it can do.")
        .statements(
            List.of(
                PolicyStatement.Builder.create()
                    .sid("DenyEverything")
                    .effect(Effect.DENY)
                    .actions(List.of("*"))
                    .resources(List.of("*"))
                    .build()))
        .build();
  }

  public Queue scanQueue() {
    return scanQueue;
  }

  public ServiceFunction scanner() {
    return scanner;
  }
}
