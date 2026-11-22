package com.burncheck.store;

/** Key and index attribute names shared by the table definitions and the repositories. */
public final class Keys {

  /** Firebase uid: partition key of every user-owned table. */
  public static final String UID = "uid";

  public static final String LINK_ID = "linkId";
  public static final String SCAN_ID = "scanId";
  public static final String FINDING_ID = "findingId";
  public static final String CONNECTION_ID = "connectionId";

  /** history sort key: {@code <linkId>#<yyyy-MM-dd>} (UTC day). */
  public static final String LINK_DAY = "linkDay";

  /** records sort key: {@code <TYPE>#<id>}, e.g. {@code PLAN#<uuid>}. */
  public static final String RECORD_KEY = "recordKey";

  /** reference table keys, e.g. {@code PRICE#ec2#ap-south-1} / usage type, {@code FX#USD-INR}. */
  public static final String PK = "pk";

  public static final String SK = "sk";

  /** LSI sort key {@code <linkId>#<scanId>} or {@code <linkId>#<findingId>}. */
  public static final String LINK_SORT = "linkSort";

  /** Sparse LSI sort key {@code <linkId>#<fixedAt ISO-8601>}, set only on fixed findings. */
  public static final String LINK_FIXED_AT = "linkFixedAt";

  /** Sparse GSI key: UTC hour "00".."23" of a link's daily scan; absent when not scheduled. */
  public static final String SCAN_SLOT = "scanSlot";

  /** Sparse GSI key on users: present only while an account deletion is unfinished. */
  public static final String DELETION_STATE = "deletionState";

  public static final String DELETION_REQUESTED_AT = "deletionRequestedAt";

  /** Sparse GSI key on records, e.g. {@code WRONG_REPORT#OPEN}, for admin queues. */
  public static final String QUEUE = "queue";

  public static final String CREATED_AT = "createdAt";

  /** TTL attribute (epoch seconds) on every table that expires items. */
  public static final String EXPIRES_AT = "expiresAt";

  private Keys() {}
}
