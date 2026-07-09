package com.iflytek.skillhub.dto;

/**
 * Result of backfilling existing active users into the default namespace.
 *
 * @param totalProcessed total active users scanned
 * @param createdCount   new memberships created
 * @param existingCount  users that were already members
 */
public record DefaultNamespaceBackfillResponse(
        int totalProcessed,
        int createdCount,
        int existingCount
) {}
