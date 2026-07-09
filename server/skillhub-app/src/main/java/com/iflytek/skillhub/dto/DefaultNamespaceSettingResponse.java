package com.iflytek.skillhub.dto;

import com.iflytek.skillhub.domain.namespace.NamespaceStatus;
import com.iflytek.skillhub.domain.namespace.NamespaceType;

import java.time.Instant;

/**
 * Current default namespace setting with the resolved namespace summary.
 */
public record DefaultNamespaceSettingResponse(
        String slug,
        String displayName,
        NamespaceStatus status,
        NamespaceType type,
        String description,
        Instant updatedAt
) {}
