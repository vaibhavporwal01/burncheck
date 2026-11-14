package com.burncheck.archfixture.frameworks.domain;

import com.amazonaws.services.lambda.runtime.Context;

/** Breaks the rule: the Lambda runtime in the domain layer. */
public record UsesLambdaRuntime(Context context) {}
