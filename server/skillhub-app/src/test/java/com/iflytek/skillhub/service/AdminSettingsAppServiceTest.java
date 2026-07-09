package com.iflytek.skillhub.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

import com.iflytek.skillhub.domain.audit.AuditLogService;
import com.iflytek.skillhub.domain.namespace.DefaultNamespaceMembershipService;
import com.iflytek.skillhub.domain.namespace.Namespace;
import com.iflytek.skillhub.domain.namespace.NamespaceMemberRepository;
import com.iflytek.skillhub.domain.namespace.NamespaceRepository;
import com.iflytek.skillhub.domain.namespace.NamespaceRole;
import com.iflytek.skillhub.domain.namespace.NamespaceStatus;
import com.iflytek.skillhub.domain.namespace.NamespaceType;
import com.iflytek.skillhub.domain.setting.PlatformSetting;
import com.iflytek.skillhub.domain.setting.PlatformSettingRepository;
import com.iflytek.skillhub.domain.setting.PublishReviewPolicyService;
import com.iflytek.skillhub.domain.shared.exception.DomainBadRequestException;
import com.iflytek.skillhub.domain.user.UserAccount;
import com.iflytek.skillhub.domain.user.UserAccountRepository;
import com.iflytek.skillhub.domain.user.UserStatus;
import com.iflytek.skillhub.dto.DefaultNamespaceBackfillResponse;
import com.iflytek.skillhub.dto.PublishReviewSettingResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class AdminSettingsAppServiceTest {

    @Mock private PlatformSettingRepository platformSettingRepository;
    @Mock private NamespaceRepository namespaceRepository;
    @Mock private NamespaceMemberRepository namespaceMemberRepository;
    @Mock private UserAccountRepository userAccountRepository;
    @Mock private AuditLogService auditLogService;
    @Mock private PublishReviewPolicyService publishReviewPolicyService;

    private DefaultNamespaceMembershipService defaultNamespaceMembershipService;
    private AdminSettingsAppService service;

    @BeforeEach
    void setUp() {
        defaultNamespaceMembershipService = new DefaultNamespaceMembershipService(
                platformSettingRepository, namespaceRepository, namespaceMemberRepository);
        service = new AdminSettingsAppService(
                platformSettingRepository,
                namespaceRepository,
                namespaceMemberRepository,
                userAccountRepository,
                defaultNamespaceMembershipService,
                publishReviewPolicyService,
                auditLogService);
    }

    @Test
    void getDefaultNamespace_returnsResolvedNamespace() throws Exception {
        Namespace team = newNamespace("my-team", "My Team", 2L, NamespaceType.TEAM);
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.of(new PlatformSetting(
                        DefaultNamespaceMembershipService.SETTING_KEY, "my-team")));
        when(namespaceRepository.findBySlug("my-team")).thenReturn(Optional.of(team));

        var response = service.getDefaultNamespace();

        assertThat(response.slug()).isEqualTo("my-team");
        assertThat(response.status()).isEqualTo(NamespaceStatus.ACTIVE);
    }

    @Test
    void getDefaultNamespace_throwsWhenNotConfigured() {
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getDefaultNamespace())
                .isInstanceOf(DomainBadRequestException.class);
    }

    @Test
    void updateDefaultNamespace_validatesNamespaceExistsAndPersistsSetting() throws Exception {
        Namespace team = newNamespace("my-team", "My Team", 2L, NamespaceType.TEAM);
        when(namespaceRepository.findBySlug("my-team")).thenReturn(Optional.of(team));
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.of(new PlatformSetting(
                        DefaultNamespaceMembershipService.SETTING_KEY, "old-team")));

        var response = service.updateDefaultNamespace(" my-team ", "admin-1", null);

        assertThat(response.slug()).isEqualTo("my-team");
        verify(platformSettingRepository).save(any(PlatformSetting.class));
        verify(auditLogService).record(eq("admin-1"), eq("PLATFORM_SETTING_UPDATE"),
                eq("PLATFORM_SETTING"), eq(null), eq(null), eq(null), eq(null), any());
    }

    @Test
    void updateDefaultNamespace_createsSettingWhenAbsent() throws Exception {
        Namespace team = newNamespace("my-team", "My Team", 2L, NamespaceType.TEAM);
        when(namespaceRepository.findBySlug("my-team")).thenReturn(Optional.of(team));
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.empty());

        var response = service.updateDefaultNamespace("my-team", "admin-1", null);

        assertThat(response.slug()).isEqualTo("my-team");
        verify(platformSettingRepository).save(any(PlatformSetting.class));
    }

    @Test
    void updateDefaultNamespace_rejectsFrozenNamespace() throws Exception {
        Namespace frozen = newNamespace("frozen-team", "Frozen", 3L, NamespaceType.TEAM);
        frozen.setStatus(NamespaceStatus.FROZEN);
        when(namespaceRepository.findBySlug("frozen-team")).thenReturn(Optional.of(frozen));

        assertThatThrownBy(() -> service.updateDefaultNamespace("frozen-team", "admin-1", null))
                .isInstanceOf(DomainBadRequestException.class);

        verify(platformSettingRepository, never()).save(any());
    }

    @Test
    void updateDefaultNamespace_rejectsMissingNamespace() {
        when(namespaceRepository.findBySlug("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateDefaultNamespace("missing", "admin-1", null))
                .isInstanceOf(DomainBadRequestException.class);
    }

    @Test
    void updateDefaultNamespace_rejectsGlobalNamespace() throws Exception {
        Namespace global = newNamespace("global", "Global", 1L, NamespaceType.GLOBAL);
        when(namespaceRepository.findBySlug("global")).thenReturn(Optional.of(global));

        assertThatThrownBy(() -> service.updateDefaultNamespace("global", "admin-1", null))
                .isInstanceOf(DomainBadRequestException.class);

        verify(platformSettingRepository, never()).save(any());
    }

    @Test
    void listEligibleNamespaces_excludesGlobalNamespace() {
        Namespace global = new Namespace("global", "Global", "system");
        global.setType(NamespaceType.GLOBAL);
        Namespace team = new Namespace("my-team", "My Team", "system");
        team.setType(NamespaceType.TEAM);
        when(namespaceRepository.findByStatus(eq(NamespaceStatus.ACTIVE), any()))
                .thenReturn(new PageImpl<>(List.of(global, team), PageRequest.of(0, 200), 2));

        var result = service.listEligibleNamespaces();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).slug()).isEqualTo("my-team");
    }

    @Test
    void backfill_assignsMissingMembersAndReportsCounts() throws Exception {
        Namespace team = newNamespace("my-team", "My Team", 2L, NamespaceType.TEAM);
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.of(new PlatformSetting(
                        DefaultNamespaceMembershipService.SETTING_KEY, "my-team")));
        when(namespaceRepository.findBySlug("my-team")).thenReturn(Optional.of(team));

        UserAccount u1 = new UserAccount("usr_1", "alice", null, null);
        UserAccount u2 = new UserAccount("usr_2", "bob", null, null);
        when(userAccountRepository.search(eq(null), eq(UserStatus.ACTIVE), any()))
                .thenReturn(new PageImpl<>(List.of(u1, u2), PageRequest.of(0, 500), 2));
        when(namespaceMemberRepository.findByNamespaceIdAndUserId(2L, "usr_1")).thenReturn(Optional.empty());
        when(namespaceMemberRepository.findByNamespaceIdAndUserId(2L, "usr_2"))
                .thenReturn(Optional.of(new com.iflytek.skillhub.domain.namespace.NamespaceMember(2L, "usr_2", NamespaceRole.MEMBER)));

        DefaultNamespaceBackfillResponse response = service.backfill("admin-1", null);

        assertThat(response.totalProcessed()).isEqualTo(2);
        assertThat(response.createdCount()).isEqualTo(1);
        assertThat(response.existingCount()).isEqualTo(1);
        verify(namespaceMemberRepository).save(any());
        verify(auditLogService).record(eq("admin-1"), eq("PLATFORM_SETTING_BACKFILL"),
                eq("PLATFORM_SETTING"), eq(null), eq(null), eq(null), eq(null), any());
    }

    @Test
    void backfill_throwsWhenNotConfigured() {
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.backfill("admin-1", null))
                .isInstanceOf(DomainBadRequestException.class);
    }

    private Namespace newNamespace(String slug, String displayName, Long id, NamespaceType type) throws Exception {
        Namespace ns = new Namespace(slug, displayName, "system");
        ns.setType(type);
        Field field = Namespace.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(ns, id);
        return ns;
    }

    @Test
    void getPublishReviewSetting_returnsFalseWhenSettingAbsent() {
        when(platformSettingRepository.findById(PublishReviewPolicyService.SETTING_KEY))
                .thenReturn(Optional.empty());
        when(publishReviewPolicyService.isMemberPublishReviewRequired()).thenReturn(false);

        PublishReviewSettingResponse response = service.getPublishReviewSetting();

        assertThat(response.reviewRequired()).isFalse();
        assertThat(response.updatedAt()).isNull();
    }

    @Test
    void getPublishReviewSetting_returnsTrueWhenConfigured() {
        PlatformSetting setting = new PlatformSetting(PublishReviewPolicyService.SETTING_KEY, "true");
        when(platformSettingRepository.findById(PublishReviewPolicyService.SETTING_KEY))
                .thenReturn(Optional.of(setting));
        when(publishReviewPolicyService.isMemberPublishReviewRequired()).thenReturn(true);

        PublishReviewSettingResponse response = service.getPublishReviewSetting();

        assertThat(response.reviewRequired()).isTrue();
    }

    @Test
    void updatePublishReviewSetting_persistsValueAndAudits() {
        when(platformSettingRepository.findById(PublishReviewPolicyService.SETTING_KEY))
                .thenReturn(Optional.empty());

        PublishReviewSettingResponse response = service.updatePublishReviewSetting(true, "admin-1", null);

        assertThat(response.reviewRequired()).isTrue();
        verify(platformSettingRepository).save(any(PlatformSetting.class));
        verify(auditLogService).record(eq("admin-1"), eq("PLATFORM_SETTING_UPDATE"),
                eq("PLATFORM_SETTING"), eq(null), eq(null), eq(null), eq(null), any());
    }
}
