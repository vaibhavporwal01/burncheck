package com.burncheck.scanner.entry;

/** The scan-queue message body. Unknown fields are rejected when parsing. */
record ScanMessage(String uid, String linkId, String scanId) {}
