package com.iflytek.skillhub.dto;

import java.time.Instant;

/**
 * Current publish-review policy setting.
 *
 * @param reviewRequired whether ordinary member publishes to team namespaces
 *                       must go through review
 * @param updatedAt      last update timestamp of the setting
 */
public record PublishReviewSettingResponse(
        boolean reviewRequired,
        Instant updatedAt
) {}
