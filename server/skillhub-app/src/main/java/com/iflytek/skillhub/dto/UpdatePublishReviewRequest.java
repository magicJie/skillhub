package com.iflytek.skillhub.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request body for updating the member publish-review policy.
 */
public record UpdatePublishReviewRequest(
        @NotNull(message = "{error.badRequest}")
        Boolean reviewRequired
) {}
