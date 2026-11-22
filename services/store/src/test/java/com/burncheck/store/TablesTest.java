package com.burncheck.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.burncheck.store.TableSpec.Index;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TablesTest {

  @Test
  void tableNamesAreUnique() {
    Set<String> names = new HashSet<>();
    Tables.ALL.forEach(t -> assertTrue(names.add(t.suffix()), t.suffix()));
  }

  @Test
  void everyUserOwnedTableIsKeyedByUid() {
    Tables.ownedByUser().forEach(t -> assertEquals(Keys.UID, t.partitionKey(), t.suffix()));
  }

  /** Account deletion walks ownedByUser(); only global reference data may be outside it. */
  @Test
  void onlyReferenceDataIsNotOwnedByAUser() {
    assertEquals(
        List.of(Tables.REFERENCE), Tables.ALL.stream().filter(t -> !t.ownedByUser()).toList());
  }

  @Test
  void localIndexesShareTheTablePartitionKey() {
    Tables.ALL.forEach(t ->
        t.localIndexes().forEach(i -> assertEquals(t.partitionKey(), i.partitionKey(), i.name())));
  }

  @Test
  void indexNamesAreUniquePerTable() {
    Tables.ALL.forEach(t -> {
      Set<String> names = new HashSet<>();
      t.globalIndexes().forEach(i -> assertTrue(names.add(i.name()), t.suffix() + "." + i.name()));
      t.localIndexes().forEach(i -> assertTrue(names.add(i.name()), t.suffix() + "." + i.name()));
    });
  }

  @Test
  void userOwnedTableMustUseUid() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new TableSpec(
                "bad", "id", Optional.empty(), Optional.empty(), true, List.of(), List.of()));
  }

  @Test
  void includeProjectionNeedsAttributes() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new Index("bad", Keys.UID, Optional.empty(), TableSpec.Projection.INCLUDE, List.of()));
  }
}
