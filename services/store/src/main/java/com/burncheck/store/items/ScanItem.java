package com.burncheck.store.items;

import java.util.List;
import java.util.Map;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

/**
 * One scan in the {@code scans} table ({@link com.burncheck.store.Tables#SCANS}): its status, the
 * worker lease, and the report summary.
 *
 * <p>Lease: a worker that takes the scan sets {@code status=RUNNING}, a fresh {@code attemptId} and
 * {@code leaseUntil}. Every later write by that worker is conditional on its {@code attemptId}, so
 * a worker whose lease expired and was taken over cannot overwrite the newer attempt.
 */
@DynamoDbBean
public class ScanItem {

  private String uid;
  private String scanId;
  private String linkId;
  private String linkSort;
  private String status;
  private String attemptId;
  private Long leaseUntil;
  private String startedAt;
  private String finishedAt;
  private String failureReason;
  private Integer checkRegistryVersion;
  private Integer findingCount;
  private Map<String, Integer> severityCounts;
  private List<String> coverageGaps;
  private List<String> coverageNotes;
  private Long expiresAt;
  private Long burnLowCents;
  private Long burnHighCents;
  private String burnBasis;
  private String runwayOn;
  private Long runwayDaysLeft;

  @DynamoDbPartitionKey
  public String getUid() {
    return uid;
  }

  public void setUid(String uid) {
    this.uid = uid;
  }

  @DynamoDbSortKey
  public String getScanId() {
    return scanId;
  }

  public void setScanId(String scanId) {
    this.scanId = scanId;
  }

  public String getLinkId() {
    return linkId;
  }

  public void setLinkId(String linkId) {
    this.linkId = linkId;
  }

  /** {@code <linkId>#<scanId>}, sort key of the {@code byLink} LSI. */
  public String getLinkSort() {
    return linkSort;
  }

  public void setLinkSort(String linkSort) {
    this.linkSort = linkSort;
  }

  /** QUEUED, RUNNING, COMPLETED, PARTIAL, BLOCKED or FAILED. */
  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public String getAttemptId() {
    return attemptId;
  }

  public void setAttemptId(String attemptId) {
    this.attemptId = attemptId;
  }

  /** Epoch seconds after which another delivery may take the scan over. */
  public Long getLeaseUntil() {
    return leaseUntil;
  }

  public void setLeaseUntil(Long leaseUntil) {
    this.leaseUntil = leaseUntil;
  }

  /** UTC ISO-8601 instant. */
  public String getStartedAt() {
    return startedAt;
  }

  public void setStartedAt(String startedAt) {
    this.startedAt = startedAt;
  }

  /** UTC ISO-8601 instant. */
  public String getFinishedAt() {
    return finishedAt;
  }

  public void setFinishedAt(String finishedAt) {
    this.finishedAt = finishedAt;
  }

  /** Set with BLOCKED or FAILED, e.g. KILL_SWITCH or ACCESS_DENIED. */
  public String getFailureReason() {
    return failureReason;
  }

  public void setFailureReason(String failureReason) {
    this.failureReason = failureReason;
  }

  public Integer getCheckRegistryVersion() {
    return checkRegistryVersion;
  }

  public void setCheckRegistryVersion(Integer checkRegistryVersion) {
    this.checkRegistryVersion = checkRegistryVersion;
  }

  public Integer getFindingCount() {
    return findingCount;
  }

  public void setFindingCount(Integer findingCount) {
    this.findingCount = findingCount;
  }

  /** Finding count per severity name. */
  public Map<String, Integer> getSeverityCounts() {
    return severityCounts;
  }

  public void setSeverityCounts(Map<String, Integer> severityCounts) {
    this.severityCounts = severityCounts;
  }

  /** {@code <region>|<service>|<reason>} for each part of the account that could not be read. */
  public List<String> getCoverageGaps() {
    return coverageGaps;
  }

  public void setCoverageGaps(List<String> coverageGaps) {
    this.coverageGaps = coverageGaps;
  }

  /** TTL, epoch seconds. */
  /** Ids of the coverage notes (CheckRegistry.NOT_CHECKED) that apply to this scan. */
  public List<String> getCoverageNotes() {
    return coverageNotes;
  }

  public void setCoverageNotes(List<String> coverageNotes) {
    this.coverageNotes = coverageNotes;
  }

  public Long getExpiresAt() {
    return expiresAt;
  }

  public void setExpiresAt(Long expiresAt) {
    this.expiresAt = expiresAt;
  }

  /** Total estimated burn, low end, USD cents per month. */
  public Long getBurnLowCents() {
    return burnLowCents;
  }

  public void setBurnLowCents(Long burnLowCents) {
    this.burnLowCents = burnLowCents;
  }

  /** Total estimated burn, high end; equal to the low end when every cost is known. */
  public Long getBurnHighCents() {
    return burnHighCents;
  }

  public void setBurnHighCents(Long burnHighCents) {
    this.burnHighCents = burnHighCents;
  }

  /** {@code EXACT} or {@code RANGE_HIGH}: which burn the runway uses. */
  public String getBurnBasis() {
    return burnBasis;
  }

  public void setBurnBasis(String burnBasis) {
    this.burnBasis = burnBasis;
  }

  /** Projected run-out date ({@code yyyy-MM-dd}), absent when nothing runs out. */
  public String getRunwayOn() {
    return runwayOn;
  }

  public void setRunwayOn(String runwayOn) {
    this.runwayOn = runwayOn;
  }

  /** Whole days to the run-out date. */
  public Long getRunwayDaysLeft() {
    return runwayDaysLeft;
  }

  public void setRunwayDaysLeft(Long runwayDaysLeft) {
    this.runwayDaysLeft = runwayDaysLeft;
  }
}
