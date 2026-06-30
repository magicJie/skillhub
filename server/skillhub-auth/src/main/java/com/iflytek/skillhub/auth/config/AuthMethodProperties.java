package com.iflytek.skillhub.auth.config;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Controls which authentication methods are exposed and accepted by the platform.
 */
@Component
@ConfigurationProperties(prefix = "skillhub.auth.methods")
public class AuthMethodProperties {

    private boolean passwordEnabled = true;
    private boolean passwordAdminEntryOnly = false;
    private boolean registrationEnabled = true;
    private List<String> oauthEnabledProviders = List.of();
    private String primaryMethod = "";

    public boolean isPasswordEnabled() {
        return passwordEnabled;
    }

    public void setPasswordEnabled(boolean passwordEnabled) {
        this.passwordEnabled = passwordEnabled;
    }

    public boolean isPasswordAdminEntryOnly() {
        return passwordAdminEntryOnly;
    }

    public void setPasswordAdminEntryOnly(boolean passwordAdminEntryOnly) {
        this.passwordAdminEntryOnly = passwordAdminEntryOnly;
    }

    public boolean isRegistrationEnabled() {
        return registrationEnabled;
    }

    public void setRegistrationEnabled(boolean registrationEnabled) {
        this.registrationEnabled = registrationEnabled;
    }

    public List<String> getOauthEnabledProviders() {
        return oauthEnabledProviders;
    }

    public void setOauthEnabledProviders(List<String> oauthEnabledProviders) {
        this.oauthEnabledProviders = oauthEnabledProviders;
    }

    public String getPrimaryMethod() {
        return primaryMethod;
    }

    public void setPrimaryMethod(String primaryMethod) {
        this.primaryMethod = primaryMethod;
    }

    public boolean isOAuthProviderEnabled(String provider) {
        return isOAuthProviderEnabled(provider, protocolFor(provider));
    }

    public boolean isOAuthProviderEnabled(String provider, String protocol) {
        if (provider == null || provider.isBlank()) {
            return false;
        }
        Set<String> enabledProviders = normalizedOAuthEnabledProviders();
        return enabledProviders.isEmpty()
            || enabledProviders.contains(normalize(provider))
            || enabledProviders.contains(normalize(protocol));
    }

    public boolean isPrimary(String methodType, String provider, String protocol) {
        if (primaryMethod == null || primaryMethod.isBlank()) {
            return false;
        }
        String normalizedPrimary = normalize(primaryMethod);
        return normalizedPrimary.equals(normalize(methodType))
            || normalizedPrimary.equals(normalize(provider))
            || normalizedPrimary.equals(normalize(protocol));
    }

    public String protocolFor(String provider) {
        if (provider == null) {
            return "oauth2";
        }
        return switch (normalize(provider)) {
            case "keycloak", "oidc" -> "oidc";
            default -> "oauth2";
        };
    }

    public String iconFor(String provider) {
        if (provider == null) {
            return "shield";
        }
        return switch (normalize(provider)) {
            case "github" -> "github";
            case "gitlab" -> "gitlab";
            case "keycloak", "oidc" -> "key";
            default -> "shield";
        };
    }

    private Set<String> normalizedOAuthEnabledProviders() {
        return oauthEnabledProviders.stream()
            .filter(provider -> provider != null && !provider.isBlank())
            .map(this::normalize)
            .collect(Collectors.toUnmodifiableSet());
    }

    private String normalize(String provider) {
        if (provider == null) {
            return "";
        }
        return provider.trim().toLowerCase(Locale.ROOT);
    }
}
