package com.burncheck.store.items;

import java.util.Map;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

/**
 * One service's list prices in one region, on the {@code reference} table ({@link
 * com.burncheck.store.Tables#REFERENCE}). Written weekly by the pricing job and read by the scanner
 * with one Query per region.
 *
 * <p>{@code pk = PRICES#<region>}, {@code sk = <service>}. {@code prices} maps a price key (for
 * example {@code t3.micro} or {@code gp3}) to nano-USD per unit; what the unit is belongs to the
 * key's service (an hour, a GB-month, a GB). The largest item, EC2 with about 800 instance types,
 * stays far below DynamoDB's 400 KB item limit.
 */
@DynamoDbBean
public class PriceItem {

  public static final String PK_PREFIX = "PRICES#";

  /** Bumped when the meaning of a key or unit changes, so the scanner can ignore old items. */
  public static final int FORMAT = 1;

  private String pk;
  private String sk;
  private Map<String, Long> prices;
  private String fetchedAt;
  private Integer format;

  public static String pk(String region) {
    return PK_PREFIX + region;
  }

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

  public Map<String, Long> getPrices() {
    return prices;
  }

  public void setPrices(Map<String, Long> prices) {
    this.prices = prices;
  }

  /** When the job read these prices (ISO-8601 UTC). */
  public String getFetchedAt() {
    return fetchedAt;
  }

  public void setFetchedAt(String fetchedAt) {
    this.fetchedAt = fetchedAt;
  }

  public Integer getFormat() {
    return format;
  }

  public void setFormat(Integer format) {
    this.format = format;
  }
}
