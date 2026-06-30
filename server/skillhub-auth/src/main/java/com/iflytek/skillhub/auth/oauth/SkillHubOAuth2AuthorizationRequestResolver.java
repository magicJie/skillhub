package com.iflytek.skillhub.auth.oauth;

import com.iflytek.skillhub.auth.config.AuthMethodProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;

/**
 * OAuth2 authorization request resolver that preserves a sanitized post-login redirect target in
 * the HTTP session.
 */
@Component
public class SkillHubOAuth2AuthorizationRequestResolver
        implements org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver {

    private final DefaultOAuth2AuthorizationRequestResolver delegate;
    private final OAuthLoginFlowService oauthLoginFlowService;
    private final AuthMethodProperties authMethodProperties;

    public SkillHubOAuth2AuthorizationRequestResolver(ClientRegistrationRepository clientRegistrationRepository,
                                                      OAuthLoginFlowService oauthLoginFlowService,
                                                      AuthMethodProperties authMethodProperties) {
        this.delegate = new DefaultOAuth2AuthorizationRequestResolver(
                clientRegistrationRepository,
                "/oauth2/authorization"
        );
        this.oauthLoginFlowService = oauthLoginFlowService;
        this.authMethodProperties = authMethodProperties;
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
        OAuth2AuthorizationRequest authorizationRequest = delegate.resolve(request);
        assertProviderEnabled(resolveRegistrationId(request));
        oauthLoginFlowService.rememberReturnTo(request);
        return authorizationRequest;
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String clientRegistrationId) {
        assertProviderEnabled(clientRegistrationId);
        OAuth2AuthorizationRequest authorizationRequest = delegate.resolve(request, clientRegistrationId);
        oauthLoginFlowService.rememberReturnTo(request);
        return authorizationRequest;
    }

    private void assertProviderEnabled(String registrationId) {
        if (registrationId != null && !authMethodProperties.isOAuthProviderEnabled(registrationId)) {
            OAuth2Error error = new OAuth2Error(
                "access_denied",
                "OAuth provider is disabled: " + registrationId,
                null
            );
            throw new OAuth2AuthenticationException(error);
        }
    }

    private String resolveRegistrationId(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isBlank() && requestUri.startsWith(contextPath)) {
            requestUri = requestUri.substring(contextPath.length());
        }
        String authorizationBaseUri = "/oauth2/authorization/";
        if (!requestUri.startsWith(authorizationBaseUri)) {
            return null;
        }
        return requestUri.substring(authorizationBaseUri.length());
    }
}
