package com.burncheck.infra.constructs;

import com.burncheck.infra.StageConfig;
import java.util.Map;
import software.amazon.awscdk.Duration;
import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.services.iam.Role;
import software.amazon.awscdk.services.iam.ServicePrincipal;
import software.amazon.awscdk.services.lambda.Alias;
import software.amazon.awscdk.services.lambda.Architecture;
import software.amazon.awscdk.services.lambda.Code;
import software.amazon.awscdk.services.lambda.Function;
import software.amazon.awscdk.services.lambda.Runtime;
import software.amazon.awscdk.services.lambda.SnapStartConf;
import software.amazon.awscdk.services.logs.LogGroup;
import software.amazon.awscdk.services.logs.RetentionDays;
import software.constructs.Construct;

/**
 * The one way a BurnCheck Lambda is defined, so the defaults cannot drift between services:
 *
 * <ul>
 *   <li>Java 21 on arm64 with SnapStart, invoked only through the {@code live} alias (SnapStart
 *       applies to published versions, never to $LATEST)
 *   <li>its own role that starts with one permission: writing to its own log group
 *   <li>a log group with 14-day retention
 *   <li>no VPC (so no NAT gateway) and no reserved concurrency
 * </ul>
 */
public final class ServiceFunction extends Construct {

  private final Function function;
  private final Alias alias;
  private final Role role;

  /**
   * @param name suffix for the function name, e.g. "scanner" gives "burncheck-dev-scanner"
   * @param service the service module whose Lambda package this function runs
   * @param handler the handler as "fully.qualified.Class::method"
   * @param roleName a fixed role name, or null to let CloudFormation generate one
   * @param environment non-secret settings only; secrets are read from SSM at runtime
   */
  public record Props(
      StageConfig config,
      String name,
      String service,
      String handler,
      int memoryMb,
      Duration timeout,
      String roleName,
      Map<String, String> environment) {}

  public ServiceFunction(Construct scope, String id, Props props) {
    super(scope, id);
    String functionName = props.config().name(props.name());

    Role.Builder roleBuilder =
        Role.Builder.create(this, "Role")
            .assumedBy(new ServicePrincipal("lambda.amazonaws.com"))
            .description("Execution role for " + functionName);
    if (props.roleName() != null) {
      roleBuilder.roleName(props.roleName());
    }
    this.role = roleBuilder.build();

    LogGroup logGroup =
        LogGroup.Builder.create(this, "Logs")
            .logGroupName("/aws/lambda/" + functionName)
            .retention(RetentionDays.TWO_WEEKS)
            .removalPolicy(RemovalPolicy.DESTROY)
            .build();
    logGroup.grantWrite(role);

    this.function =
        Function.Builder.create(this, "Function")
            .functionName(functionName)
            .runtime(Runtime.JAVA_21)
            .architecture(Architecture.ARM_64)
            .handler(props.handler())
            .code(Code.fromAsset(StageConfig.lambdaAsset(props.service())))
            .memorySize(props.memoryMb())
            .timeout(props.timeout())
            .role(role)
            .logGroup(logGroup)
            .snapStart(SnapStartConf.ON_PUBLISHED_VERSIONS)
            .environment(props.environment())
            .build();

    this.alias =
        Alias.Builder.create(this, "Live")
            .aliasName("live")
            .version(function.getCurrentVersion())
            .build();
  }

  public Function function() {
    return function;
  }

  /** The published, SnapStart-enabled version. Every trigger must target this, not the function. */
  public Alias alias() {
    return alias;
  }

  public Role role() {
    return role;
  }
}
