package com.burncheck.store.items;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

/**
 * The cached USD to INR reference rate on the {@code reference} table ({@link
 * com.burncheck.store.Tables#REFERENCE}): one item, {@code pk = FX}, {@code sk = USD-INR}.
 *
 * <p>{@code rate}, {@code rateDate} and {@code fetchedAt} always describe the last good fetch.
 * {@code lastAttemptAt} and {@code lastAttemptOk} describe the latest try, so a failed day keeps
 * the last good rate and marks it stale. The rate is a decimal string, never a float.
 */
@DynamoDbBean
public class FxItem {

  public static final String PK = "FX";
  public static final String USD_INR = "USD-INR";

  private String pk;
  private String sk;
  private String rate;
  private String rateDate;
  private String fetchedAt;
  private String lastAttemptAt;
  private Boolean lastAttemptOk;

  @DynamoDbPartitionKey
  public String getPk() {
    return pk;
  }

  public void setPk(String pk) {
    this.pk = pk;
  }

  @DynamoDbSortKey
  public String getSk() {
    return sk;
  }

  public void setSk(String sk) {
    this.sk = sk;
  }

  /** INR per USD as a plain decimal string, e.g. {@code 92.99}. */
  public String getRate() {
    return rate;
  }

  public void setRate(String rate) {
    this.rate = rate;
  }

  /** The ECB reference date of {@code rate} ({@code yyyy-MM-dd}). */
  public String getRateDate() {
    return rateDate;
  }

  public void setRateDate(String rateDate) {
    this.rateDate = rateDate;
  }

  /** When the last good rate was fetched (ISO-8601 UTC). */
  public String getFetchedAt() {
    return fetchedAt;
  }

  public void setFetchedAt(String fetchedAt) {
    this.fetchedAt = fetchedAt;
  }

  public String getLastAttemptAt() {
    return lastAttemptAt;
  }

  public void setLastAttemptAt(String lastAttemptAt) {
    this.lastAttemptAt = lastAttemptAt;
  }

  public Boolean getLastAttemptOk() {
    return lastAttemptOk;
  }

  public void setLastAttemptOk(Boolean lastAttemptOk) {
    this.lastAttemptOk = lastAttemptOk;
  }
}
