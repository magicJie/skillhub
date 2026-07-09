package com.iflytek.skillhub.dto.cli;

import java.util.List;

/**
 * Response for {@code GET /api/cli/v1/auth/namespaces}. Combines the
 * platform-configured default namespace slug with the namespaces the caller
 * belongs to, so the CLI can route publish to the default namespace without
 * requiring the user to pass {@code --namespace} explicitly.
 */
public record CliMyNamespacesResponse(
        String defaultNamespace,
        List<CliNamespaceItem> namespaces
) {}
