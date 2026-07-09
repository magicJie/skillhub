package com.iflytek.skillhub.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for updating the default namespace setting.
 */
public record UpdateDefaultNamespaceRequest(
        @NotBlank(message = "{error.badRequest}")
        String slug
) {}
