package com.iflytek.skillhub.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.iflytek.skillhub.auth.bootstrap.PassiveSessionAuthenticator;
import com.iflytek.skillhub.auth.config.AuthMethodProperties;
import com.iflytek.skillhub.auth.direct.DirectAuthProvider;
import com.iflytek.skillhub.auth.direct.DirectAuthRequest;
import com.iflytek.skillhub.auth.rbac.PlatformPrincipal;
import com.iflytek.skillhub.config.AuthSessionBootstrapProperties;
import com.iflytek.skillhub.config.DirectAuthProperties;
import com.iflytek.skillhub.dto.AuthMethodResponse;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.security.oauth2.client.OAuth2ClientProperties;

class AuthMethodCatalogTest {

    @Test
    void listMethodsShouldUseProviderDisplayNamesForCompatibleAuthMethods() {
        OAuth2ClientProperties oauthProperties = new OAuth2ClientProperties();
        DirectAuthProperties directAuthProperties = new DirectAuthProperties();
        directAuthProperties.setEnabled(true);
        AuthSessionBootstrapProperties bootstrapProperties = new AuthSessionBootstrapProperties();
        bootstrapProperties.setEnabled(true);

        DirectAuthProvider directProvider = new DirectAuthProvider() {
            @Override
            public String providerCode() {
                return "private-sso";
            }

            @Override
            public String displayName() {
                return "Enterprise Password";
            }

            @Override
            public PlatformPrincipal authenticate(DirectAuthRequest request) {
                throw new UnsupportedOperationException("not used in catalog test");
            }
        };

        PassiveSessionAuthenticator bootstrapProvider = new PassiveSessionAuthenticator() {
            @Override
            public String providerCode() {
                return "private-sso";
            }

            @Override
            public String displayName() {
                return "Enterprise SSO";
            }

            @Override
            public Optional<PlatformPrincipal> authenticate(jakarta.servlet.http.HttpServletRequest request) {
                return Optional.empty();
            }
        };

        AuthMethodCatalog catalog = new AuthMethodCatalog(
            oauthProperties,
            new AuthMethodProperties(),
            directAuthProperties,
            bootstrapProperties,
            List.of(directProvider),
            List.of(bootstrapProvider)
        );

        assertThat(catalog.listMethods(null))
            .extracting(method -> method.id() + ":" + method.displayName())
            .contains(
                "local-password:Local Account",
                "direct-private-sso:Enterprise Password",
                "bootstrap-private-sso:Enterprise SSO"
            );
    }

    @Test
    void listMethodsShouldFallBackToProviderCodeWhenDisplayNameIsNotOverridden() {
        OAuth2ClientProperties oauthProperties = new OAuth2ClientProperties();
        DirectAuthProperties directAuthProperties = new DirectAuthProperties();
        directAuthProperties.setEnabled(true);
        AuthSessionBootstrapProperties bootstrapProperties = new AuthSessionBootstrapProperties();
        bootstrapProperties.setEnabled(true);

        DirectAuthProvider directProvider = new DirectAuthProvider() {
            @Override
            public String providerCode() {
                return "private-sso";
            }

            @Override
            public PlatformPrincipal authenticate(DirectAuthRequest request) {
                return mock(PlatformPrincipal.class);
            }
        };

        PassiveSessionAuthenticator bootstrapProvider = new PassiveSessionAuthenticator() {
            @Override
            public String providerCode() {
                return "private-sso";
            }

            @Override
            public Optional<PlatformPrincipal> authenticate(jakarta.servlet.http.HttpServletRequest request) {
                return Optional.empty();
            }
        };

        AuthMethodCatalog catalog = new AuthMethodCatalog(
            oauthProperties,
            new AuthMethodProperties(),
            directAuthProperties,
            bootstrapProperties,
            List.of(directProvider),
            List.of(bootstrapProvider)
        );

        assertThat(catalog.listMethods(null))
            .extracting(method -> method.id() + ":" + method.displayName())
            .contains(
                "direct-private-sso:private-sso",
                "bootstrap-private-sso:private-sso"
            );
    }

    @Test
    void listMethodsShouldHonorConfiguredEnabledMethods() {
        OAuth2ClientProperties oauthProperties = new OAuth2ClientProperties();
        oauthProperties.getRegistration().put("github", oauthRegistration("GitHub"));
        oauthProperties.getRegistration().put("keycloak", oauthRegistration("Keycloak"));

        AuthMethodProperties authMethodProperties = new AuthMethodProperties();
        authMethodProperties.setPasswordEnabled(false);
        authMethodProperties.setOauthEnabledProviders(List.of("keycloak"));
        authMethodProperties.setPrimaryMethod("oidc");

        AuthMethodCatalog catalog = new AuthMethodCatalog(
            oauthProperties,
            authMethodProperties,
            new DirectAuthProperties(),
            new AuthSessionBootstrapProperties(),
            List.of(),
            List.of()
        );

        assertThat(catalog.listMethods(null))
            .extracting(method -> method.id() + ":" + method.displayName())
            .containsExactly("oauth-keycloak:Keycloak");
        assertThat(catalog.listMethods(null).getFirst())
            .extracting("protocol", "icon", "primary", "registrationEnabled")
            .containsExactly("oidc", "key", true, true);
    }

    @Test
    void listMethodsShouldAllowPasswordLoginWhileDisablingSelfRegistration() {
        AuthMethodProperties authMethodProperties = new AuthMethodProperties();
        authMethodProperties.setRegistrationEnabled(false);

        AuthMethodCatalog catalog = new AuthMethodCatalog(
            new OAuth2ClientProperties(),
            authMethodProperties,
            new DirectAuthProperties(),
            new AuthSessionBootstrapProperties(),
            List.of(),
            List.of()
        );

        assertThat(catalog.listMethods(null))
            .singleElement()
            .extracting("id", "registrationEnabled")
            .containsExactly("local-password", false);
    }

    @Test
    void listMethodsShouldHidePasswordLoginUntilAdminEntryWhenConfigured() {
        OAuth2ClientProperties oauthProperties = new OAuth2ClientProperties();
        oauthProperties.getRegistration().put("keycloak", oauthRegistration("Keycloak"));

        AuthMethodProperties authMethodProperties = new AuthMethodProperties();
        authMethodProperties.setPasswordAdminEntryOnly(true);
        authMethodProperties.setOauthEnabledProviders(List.of("keycloak"));

        AuthMethodCatalog catalog = new AuthMethodCatalog(
            oauthProperties,
            authMethodProperties,
            new DirectAuthProperties(),
            new AuthSessionBootstrapProperties(),
            List.of(),
            List.of()
        );

        assertThat(catalog.listMethods(null))
            .extracting(AuthMethodResponse::id)
            .containsExactly("oauth-keycloak");

        assertThat(catalog.listMethods(null, true))
            .extracting(AuthMethodResponse::id)
            .containsExactly("local-password", "oauth-keycloak");
    }

    @Test
    void listOAuthProvidersShouldHonorConfiguredProviderAllowlist() {
        OAuth2ClientProperties oauthProperties = new OAuth2ClientProperties();
        oauthProperties.getRegistration().put("github", oauthRegistration("GitHub"));
        oauthProperties.getRegistration().put("keycloak", oauthRegistration("Keycloak"));

        AuthMethodProperties authMethodProperties = new AuthMethodProperties();
        authMethodProperties.setOauthEnabledProviders(List.of("OIDC"));

        AuthMethodCatalog catalog = new AuthMethodCatalog(
            oauthProperties,
            authMethodProperties,
            new DirectAuthProperties(),
            new AuthSessionBootstrapProperties(),
            List.of(),
            List.of()
        );

        assertThat(catalog.listOAuthProviders("/dashboard"))
            .extracting(provider -> provider.id() + ":" + provider.authorizationUrl())
            .containsExactly("keycloak:/oauth2/authorization/keycloak?returnTo=%2Fdashboard");
    }

    private OAuth2ClientProperties.Registration oauthRegistration(String clientName) {
        OAuth2ClientProperties.Registration registration = new OAuth2ClientProperties.Registration();
        registration.setClientName(clientName);
        registration.setClientId("client");
        registration.setClientSecret("secret");
        return registration;
    }
}
