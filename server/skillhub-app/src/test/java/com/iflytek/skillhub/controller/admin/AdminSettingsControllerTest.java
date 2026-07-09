package com.iflytek.skillhub.controller.admin;

import com.iflytek.skillhub.TestRedisConfig;
import com.iflytek.skillhub.auth.rbac.PlatformPrincipal;
import com.iflytek.skillhub.domain.namespace.NamespaceStatus;
import com.iflytek.skillhub.domain.namespace.NamespaceType;
import com.iflytek.skillhub.dto.DefaultNamespaceBackfillResponse;
import com.iflytek.skillhub.dto.DefaultNamespaceSettingResponse;
import com.iflytek.skillhub.service.AdminSettingsAppService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestRedisConfig.class)
class AdminSettingsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminSettingsAppService adminSettingsAppService;

    private UsernamePasswordAuthenticationToken superAdminAuth() {
        PlatformPrincipal principal = new PlatformPrincipal(
                "admin-1", "admin", "admin@example.com", "", "github", Set.of("SUPER_ADMIN"));
        return new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")));
    }

    private UsernamePasswordAuthenticationToken userAuth() {
        PlatformPrincipal principal = new PlatformPrincipal(
                "user-1", "user", "user@example.com", "", "github", Set.of("USER"));
        return new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
    }

    @Test
    void getDefaultNamespace_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/settings/default-namespace"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getDefaultNamespace_withUserRole_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/settings/default-namespace").with(authentication(userAuth())))
                .andExpect(status().isForbidden());
    }

    @Test
    void getDefaultNamespace_withSuperAdmin_returns200() throws Exception {
        when(adminSettingsAppService.getDefaultNamespace())
                .thenReturn(new DefaultNamespaceSettingResponse(
                        "global", "Global", NamespaceStatus.ACTIVE, NamespaceType.GLOBAL,
                        "Platform-level public namespace", Instant.parse("2026-07-08T00:00:00Z")));

        mockMvc.perform(get("/api/v1/admin/settings/default-namespace").with(authentication(superAdminAuth())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.slug").value("global"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void listEligibleNamespaces_withSuperAdmin_returns200() throws Exception {
        when(adminSettingsAppService.listEligibleNamespaces())
                .thenReturn(List.of(new com.iflytek.skillhub.dto.NamespaceResponse(
                        1L, "global", "Global", NamespaceStatus.ACTIVE, null, NamespaceType.GLOBAL,
                        null, null, Instant.parse("2026-07-08T00:00:00Z"), Instant.parse("2026-07-08T00:00:00Z"))));

        mockMvc.perform(get("/api/v1/admin/settings/default-namespace/eligible-namespaces")
                        .with(authentication(superAdminAuth())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].slug").value("global"));
    }

    @Test
    void updateDefaultNamespace_withSuperAdmin_returns200() throws Exception {
        when(adminSettingsAppService.updateDefaultNamespace(eq("my-team"), eq("admin-1"), any()))
                .thenReturn(new DefaultNamespaceSettingResponse(
                        "my-team", "My Team", NamespaceStatus.ACTIVE, NamespaceType.TEAM,
                        null, Instant.parse("2026-07-08T00:00:00Z")));

        mockMvc.perform(put("/api/v1/admin/settings/default-namespace")
                        .with(authentication(superAdminAuth()))
                        .with(csrf())
                        .contentType(APPLICATION_JSON)
                        .content("{\"slug\":\"my-team\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.slug").value("my-team"));

        verify(adminSettingsAppService).updateDefaultNamespace(eq("my-team"), eq("admin-1"), any());
    }

    @Test
    void updateDefaultNamespace_withUserRole_returns403() throws Exception {
        mockMvc.perform(put("/api/v1/admin/settings/default-namespace")
                        .with(authentication(userAuth()))
                        .with(csrf())
                        .contentType(APPLICATION_JSON)
                        .content("{\"slug\":\"my-team\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void backfill_withSuperAdmin_returns200() throws Exception {
        when(adminSettingsAppService.backfill(eq("admin-1"), any()))
                .thenReturn(new DefaultNamespaceBackfillResponse(10, 7, 3));

        mockMvc.perform(post("/api/v1/admin/settings/default-namespace/backfill")
                        .with(authentication(superAdminAuth()))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalProcessed").value(10))
                .andExpect(jsonPath("$.data.createdCount").value(7))
                .andExpect(jsonPath("$.data.existingCount").value(3));

        verify(adminSettingsAppService).backfill(eq("admin-1"), any());
    }
}
