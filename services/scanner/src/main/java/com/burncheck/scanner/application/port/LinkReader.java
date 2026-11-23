package com.burncheck.scanner.application.port;

import com.burncheck.scanner.domain.InvalidLinkException;
import com.burncheck.scanner.domain.ScanTarget;
import java.util.Optional;

/** Reads the stored link a scan is for. */
public interface LinkReader {

  /**
   * @return the link, or empty when the user has no such link
   * @throws InvalidLinkException when the stored link cannot be scanned (bad ARN, bad ExternalId)
   */
  Optional<ScanTarget> find(String uid, String linkId);
}
