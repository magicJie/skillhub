package com.iflytek.skillhub.domain.namespace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.iflytek.skillhub.domain.setting.PlatformSetting;
import com.iflytek.skillhub.domain.setting.PlatformSettingRepository;

@ExtendWith(MockitoExtension.class)
class DefaultNamespaceMembershipServiceTest {

    @Mock
    private PlatformSettingRepository platformSettingRepository;

    @Mock
    private NamespaceRepository namespaceRepository;

    @Mock
    private NamespaceMemberRepository namespaceMemberRepository;

    private DefaultNamespaceMembershipService service;

    @BeforeEach
    void setUp() {
        service = new DefaultNamespaceMembershipService(
                platformSettingRepository, namespaceRepository, namespaceMemberRepository);
    }

    @Test
    void ensureMember_createsMembershipWhenMissing() throws Exception {
        Namespace teamNs = new Namespace("my-team", "My Team", "system");
        setNamespaceId(teamNs, 7L);

        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.of(new PlatformSetting(
                        DefaultNamespaceMembershipService.SETTING_KEY, "my-team")));
        when(namespaceRepository.findBySlug("my-team")).thenReturn(Optional.of(teamNs));
        when(namespaceMemberRepository.findByNamespaceIdAndUserId(7L, "usr_1")).thenReturn(Optional.empty());

        service.ensureMember("usr_1");

        ArgumentCaptor<NamespaceMember> memberCaptor = ArgumentCaptor.forClass(NamespaceMember.class);
        verify(namespaceMemberRepository).save(memberCaptor.capture());
        assertThat(memberCaptor.getValue().getNamespaceId()).isEqualTo(7L);
        assertThat(memberCaptor.getValue().getUserId()).isEqualTo("usr_1");
        assertThat(memberCaptor.getValue().getRole()).isEqualTo(NamespaceRole.MEMBER);
    }

    @Test
    void ensureMember_keepsExistingMembership() throws Exception {
        Namespace teamNs = new Namespace("my-team", "My Team", "system");
        setNamespaceId(teamNs, 7L);
        NamespaceMember existing = new NamespaceMember(7L, "usr_1", NamespaceRole.ADMIN);

        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.of(new PlatformSetting(
                        DefaultNamespaceMembershipService.SETTING_KEY, "my-team")));
        when(namespaceRepository.findBySlug("my-team")).thenReturn(Optional.of(teamNs));
        when(namespaceMemberRepository.findByNamespaceIdAndUserId(7L, "usr_1")).thenReturn(Optional.of(existing));

        service.ensureMember("usr_1");

        verify(namespaceMemberRepository, never()).save(any());
    }

    @Test
    void ensureMember_skipsEnrollmentWhenNoDefaultConfigured() {
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.empty());

        service.ensureMember("usr_1");

        verify(namespaceMemberRepository, never()).save(any());
        verify(namespaceRepository, never()).findBySlug(any());
    }

    @Test
    void resolveDefaultSlug_returnsConfiguredSlugWhenPresent() {
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.of(new PlatformSetting(
                        DefaultNamespaceMembershipService.SETTING_KEY, "my-team")));

        assertThat(service.resolveDefaultSlug()).contains("my-team");
    }

    @Test
    void resolveDefaultSlug_returnsEmptyWhenSettingMissing() {
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.empty());

        assertThat(service.resolveDefaultSlug()).isEmpty();
    }

    @Test
    void resolveDefaultSlug_returnsEmptyWhenBlank() {
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.of(new PlatformSetting(
                        DefaultNamespaceMembershipService.SETTING_KEY, "   ")));

        assertThat(service.resolveDefaultSlug()).isEmpty();
    }

    @Test
    void resolveDefaultSlug_returnsEmptyWhenSetToGlobal() {
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.of(new PlatformSetting(
                        DefaultNamespaceMembershipService.SETTING_KEY, "global")));

        assertThat(service.resolveDefaultSlug()).isEmpty();
    }

    private void setNamespaceId(Namespace namespace, Long id) throws Exception {
        Field field = Namespace.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(namespace, id);
    }
}
