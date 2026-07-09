package com.iflytek.skillhub.dto.cli;

/**
 * Compact namespace summary returned to the CLI. Exposes only the fields
 * the CLI needs for publish routing and display, deliberately omitting the
 * internal governance capability flags carried by {@code MyNamespaceResponse}.
 */
public record CliNamespaceItem(String slug, String displayName, String role) {}
