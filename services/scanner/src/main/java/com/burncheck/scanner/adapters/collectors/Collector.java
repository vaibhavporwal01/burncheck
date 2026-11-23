package com.burncheck.scanner.adapters.collectors;

import com.burncheck.scanner.adapters.aws.AwsClients;
import com.burncheck.scanner.domain.inventory.ResourceKind;
import java.util.List;

/**
 * Reads one resource kind with the AWS SDK. Global collectors run once per scan in the control
 * region; regional ones once per enabled region. A collector returns everything or throws: the fan
 * out turns a throw into a coverage gap, so a half-read list never reaches the checks.
 */
public interface Collector<T> {

  ResourceKind<T> kind();

  List<T> collect(AwsClients clients, String region);
}
