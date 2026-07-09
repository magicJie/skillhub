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
        Namespace global = new Namespace("global", "Global", "system");
        setNamespaceId(global, 1L);
        NamespaceMember existing = new NamespaceMember(1L, "usr_1", NamespaceRole.ADMIN);

        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.empty());
        when(namespaceRepository.findBySlug("global")).thenReturn(Optional.of(global));
        when(namespaceMemberRepository.findByNamespaceIdAndUserId(1L, "usr_1")).thenReturn(Optional.of(existing));

        service.ensureMember("usr_1");

        verify(namespaceMemberRepository, never()).save(any());
    }

    @Test
    void resolveDefaultSlug_returnsConfiguredSlugWhenPresent() {
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.of(new PlatformSetting(
                        DefaultNamespaceMembershipService.SETTING_KEY, "my-team")));

        assertThat(service.resolveDefaultSlug()).isEqualTo("my-team");
    }

    @Test
    void resolveDefaultSlug_fallsBackToGlobalWhenSettingMissing() {
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.empty());

        assertThat(service.resolveDefaultSlug()).isEqualTo("global");
    }

    @Test
    void resolveDefaultSlug_fallsBackToGlobalWhenBlank() {
        when(platformSettingRepository.findById(DefaultNamespaceMembershipService.SETTING_KEY))
                .thenReturn(Optional.of(new PlatformSetting(
                        DefaultNamespaceMembershipService.SETTING_KEY, "   ")));

        assertThat(service.resolveDefaultSlug()).isEqualTo("global");
    }

    private void setNamespaceId(Namespace namespace, Long id) throws Exception {
        Field field = Namespace.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(namespace, id);
    }
}
