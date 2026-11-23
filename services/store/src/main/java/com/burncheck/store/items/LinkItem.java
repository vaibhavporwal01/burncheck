package com.burncheck.store.items;

import software.amazon.awssdk.enhanced.dynamodb.extensions.annotations.DynamoDbVersionAttribute;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

/**
 * One account link in the {@code links} table ({@link com.burncheck.store.Tables#LINKS}). Fields
 * are added with the code that first reads or writes them.
 *
 * <p>{@code externalId} is the secret the student's role requires on AssumeRole. It is never part
 * of {@link #toString()}, and callers must never log it.
 */
@DynamoDbBean
public class LinkItem {

  private String uid;
  private String linkId;
  private String accountId;
  private String roleArn;
  private String externalId;
  private String status;
  private Long version;

  @DynamoDbPartitionKey
  public String getUid() {
    return uid;
  }

  public void setUid(String uid) {
    this.uid = uid;
  }

  @DynamoDbSortKey
  public String getLinkId() {
    return linkId;
  }

  public void setLinkId(String linkId) {
    this.linkId = linkId;
  }

  /** The student's 12-digit AWS account id. */
  public String getAccountId() {
    return accountId;
  }

  public void setAccountId(String accountId) {
    this.accountId = accountId;
  }

  /** ARN of the student's BurnCheckReadOnly-&lt;suffix&gt; role. */
  public String getRoleArn() {
    return roleArn;
  }

  public void setRoleArn(String roleArn) {
    this.roleArn = roleArn;
  }

  public String getExternalId() {
    return externalId;
  }

  public void setExternalId(String externalId) {
    this.externalId = externalId;
  }

  /** PENDING, CONNECTED or DISCONNECTED. */
  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  /** Optimistic locking for the API and for failure-count updates (docs/adr/0004). */
  @DynamoDbVersionAttribute
  public Long getVersion() {
    return version;
  }

  public void setVersion(Long version) {
    this.version = version;
  }

  @Override
  public String toString() {
    return "LinkItem[linkId=" + linkId + ", status=" + status + "]";
  }
}
