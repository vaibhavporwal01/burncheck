package com.burncheck.api.adapters.dynamo;

import com.burncheck.api.application.port.FxRepository;
import com.burncheck.api.domain.fx.FxQuote;
import com.burncheck.api.domain.fx.FxRate;
import com.burncheck.store.items.FxItem;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.IgnoreNullsMode;

/**
 * The {@code FX / USD-INR} item on {@code reference}: GetItem and PutItem/UpdateItem only. A failed
 * attempt updates only the attempt fields, so the last good rate is never overwritten.
 */
public final class DynamoFxRepository implements FxRepository {

  private static final Key KEY =
      Key.builder().partitionValue(FxItem.PK).sortValue(FxItem.USD_INR).build();

  private final DynamoDbTable<FxItem> reference;

  public DynamoFxRepository(DynamoDbEnhancedClient client, String tableName) {
    this.reference = client.table(tableName, TableSchema.fromBean(FxItem.class));
  }

  @Override
  public Optional<FxRate> find() {
    FxItem item = reference.getItem(r -> r.key(KEY).consistentRead(true));
    if (item == null || item.getRate() == null || item.getRateDate() == null) {
      return Optional.empty();
    }
    FxQuote quote =
        new FxQuote(new BigDecimal(item.getRate()), LocalDate.parse(item.getRateDate()));
    return Optional.of(
        new FxRate(
            quote,
            Instant.parse(item.getFetchedAt()),
            !Boolean.TRUE.equals(item.getLastAttemptOk())));
  }

  @Override
  public void saveGood(FxQuote quote, Instant fetchedAt) {
    FxItem item = key();
    item.setRate(quote.rate().toPlainString());
    item.setRateDate(quote.date().toString());
    item.setFetchedAt(fetchedAt.toString());
    item.setLastAttemptAt(fetchedAt.toString());
    item.setLastAttemptOk(true);
    reference.putItem(item);
  }

  @Override
  public void markFailed(Instant attemptedAt) {
    FxItem item = key();
    item.setLastAttemptAt(attemptedAt.toString());
    item.setLastAttemptOk(false);
    // Only the attempt fields: the last good rate, its date and fetchedAt stay as they are.
    reference.updateItem(r -> r.item(item).ignoreNullsMode(IgnoreNullsMode.SCALAR_ONLY));
  }

  private static FxItem key() {
    FxItem item = new FxItem();
    item.setPk(FxItem.PK);
    item.setSk(FxItem.USD_INR);
    return item;
  }
}
