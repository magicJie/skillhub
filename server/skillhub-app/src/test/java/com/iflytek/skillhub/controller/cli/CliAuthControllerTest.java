package com.iflytek.skillhub.controller.cli;

import com.iflytek.skillhub.auth.rbac.PlatformPrincipal;
import com.iflytek.skillhub.domain.namespace.DefaultNamespaceMembershipService;
import com.iflytek.skillhub.domain.namespace.NamespaceRole;
import com.iflytek.skillhub.domain.namespace.NamespaceStatus;
import com.iflytek.skillhub.domain.namespace.NamespaceType;
import com.iflytek.skillhub.dto.MyNamespaceResponse;
import com.iflytek.skillhub.service.NamespacePortalQueryAppService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CliAuthControllerTest {
    @Autowired MockMvc mockMvc;
    @MockBean NamespacePortalQueryAppService namespacePortalQueryAppService;
    @MockBean DefaultNamespaceMembershipService defaultNamespaceMembershipService;

    private PlatformPrincipal cliPrincipal() {
        return new PlatformPrincipal(
                "user-7", "cli-user", "cli@example.com", "", "api_token", Set.of("USER"));
    }

    @Test
    void whoamiRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/cli/v1/auth/whoami"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void whoamiReturnsCliPrincipal() throws Exception {
        var auth = new UsernamePasswordAuthenticationToken(
                cliPrincipal(), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        mockMvc.perform(get("/api/cli/v1/auth/whoami").with(authentication(auth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.handle").value("user-7"))
                .andExpect(jsonPath("$.data.displayName").value("cli-user"))
                .andExpect(jsonPath("$.data.email").value("cli@example.com"));
    }

    @Test
    void namespacesRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/cli/v1/auth/namespaces"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void namespacesReturnsDefaultAndMembershipItems() throws Exception {
        given(namespacePortalQueryAppService.listMyNamespaces(any())).willReturn(List.of(
                new MyNamespaceResponse(
                        1L, "bsj", "BSJ", NamespaceStatus.ACTIVE, null, NamespaceType.TEAM,
                        null, "admin", null, null, NamespaceRole.MEMBER,
                        false, false, false, false, false, false),
                new MyNamespaceResponse(
                        2L, "research", "Research", NamespaceStatus.ACTIVE, null, NamespaceType.TEAM,
                        null, "admin", null, null, NamespaceRole.OWNER,
                        false, false, false, false, false, false)
        ));
        given(defaultNamespaceMembershipService.resolveDefaultSlug()).willReturn(Optional.of("bsj"));

        var auth = new UsernamePasswordAuthenticationToken(
                cliPrincipal(), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        mockMvc.perform(get("/api/cli/v1/auth/namespaces").with(authentication(auth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultNamespace").value("bsj"))
                .andExpect(jsonPath("$.data.namespaces[0].slug").value("bsj"))
                .andExpect(jsonPath("$.data.namespaces[0].displayName").value("BSJ"))
                .andExpect(jsonPath("$.data.namespaces[0].role").value("MEMBER"))
                .andExpect(jsonPath("$.data.namespaces[1].slug").value("research"))
                .andExpect(jsonPath("$.data.namespaces[1].role").value("OWNER"));
    }

    @Test
    void namespacesReturnsNullDefaultWhenNotConfigured() throws Exception {
        given(namespacePortalQueryAppService.listMyNamespaces(any())).willReturn(List.of());
        given(defaultNamespaceMembershipService.resolveDefaultSlug()).willReturn(Optional.empty());

        var auth = new UsernamePasswordAuthenticationToken(
                cliPrincipal(), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        mockMvc.perform(get("/api/cli/v1/auth/namespaces").with(authentication(auth)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultNamespace").doesNotExist())
                .andExpect(jsonPath("$.data.namespaces").isArray())
                .andExpect(jsonPath("$.data.namespaces").isEmpty());
    }
}
