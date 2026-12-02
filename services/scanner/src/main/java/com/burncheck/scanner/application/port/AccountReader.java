package com.burncheck.scanner.application.port;

import com.burncheck.scanner.domain.inventory.Inventory;
import java.time.Instant;

/** Read access to one student account through one assumed-role session. */
public interface AccountReader extends AutoCloseable {

  /**
   * Reads every enabled region. Failures in one region or service become coverage gaps; this throws
   * only when nothing can be read at all.
   *
   * @param deadline stop starting new work after this instant; unfinished work becomes gaps
   */
  Inventory read(Instant deadline);

  /** Where the last {@link #read} spent its time; {@link ReadTimings#NONE} before any read. */
  default ReadTimings timings() {
    return ReadTimings.NONE;
  }

  @Override
  void close();
}
