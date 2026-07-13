package com.iflytek.skillhub.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.iflytek.skillhub.domain.audit.AuditLogService;
import com.iflytek.skillhub.domain.namespace.Namespace;
import com.iflytek.skillhub.domain.namespace.NamespaceRepository;
import com.iflytek.skillhub.domain.namespace.NamespaceRole;
import com.iflytek.skillhub.domain.review.ReviewService;
import com.iflytek.skillhub.domain.shared.exception.DomainBadRequestException;
import com.iflytek.skillhub.domain.skill.Skill;
import com.iflytek.skillhub.domain.skill.SkillRepository;
import com.iflytek.skillhub.domain.skill.SkillVersion;
import com.iflytek.skillhub.domain.skill.SkillVersionRepository;
import com.iflytek.skillhub.domain.skill.SkillVersionStatus;
import com.iflytek.skillhub.domain.skill.SkillVisibility;
import com.iflytek.skillhub.domain.skill.service.SkillGovernanceService;
import com.iflytek.skillhub.domain.skill.service.SkillPublishService;
import com.iflytek.skillhub.domain.skill.service.SkillReviewSubmitService;
import com.iflytek.skillhub.domain.skill.service.SkillSlugResolutionService;
import com.iflytek.skillhub.dto.AdminSkillActionRequest;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

class SkillLifecycleAppServiceTest {

    private final NamespaceRepository namespaceRepository = mock(NamespaceRepository.class);
    private final SkillRepository skillRepository = mock(SkillRepository.class);
    private final SkillVersionRepository skillVersionRepository = mock(SkillVersionRepository.class);
    private final SkillGovernanceService skillGovernanceService = mock(SkillGovernanceService.class);
    private final ReviewService reviewService = mock(ReviewService.class);
    private final SkillPublishService skillPublishService = mock(SkillPublishService.class);
    private final SkillReviewSubmitService skillReviewSubmitService = mock(SkillReviewSubmitService.class);
    private final AuditLogService auditLogService = mock(AuditLogService.class);
    private final SkillSlugResolutionService skillSlugResolutionService = mock(SkillSlugResolutionService.class);
    private final SkillLifecycleAppService service = new SkillLifecycleAppService(
            namespaceRepository,
            skillRepository,
            skillVersionRepository,
            skillGovernanceService,
            reviewService,
            skillPublishService,
            skillReviewSubmitService,
            auditLogService,
            skillSlugResolutionService
    );

    @Test
    void archiveSkill_resolvesNamespaceAndDelegatesLifecycleMutation() {
        Namespace namespace = new Namespace("global", "Global", "owner-1");
        ReflectionTestUtils.setField(namespace, "id", 7L);
        Skill skill = new Skill(7L, "demo-skill", "owner-1", SkillVisibility.PUBLIC);
        ReflectionTestUtils.setField(skill, "id", 11L);
        skill.setStatus(com.iflytek.skillhub.domain.skill.SkillStatus.ARCHIVED);

        when(namespaceRepository.findBySlug("global")).thenReturn(Optional.of(namespace));
        when(skillSlugResolutionService.resolve(7L, "demo-skill", "owner-1", SkillSlugResolutionService.Preference.CURRENT_USER))
                .thenReturn(skill);
        when(skillGovernanceService.archiveSkill(eq(11L), eq("owner-1"), anyMap(), nullable(String.class), nullable(String.class), eq("cleanup")))
                .thenReturn(skill);

        var response = service.archiveSkill(
                "global",
                "demo-skill",
                new AdminSkillActionRequest("cleanup"),
                "owner-1",
                Map.of(7L, NamespaceRole.OWNER),
                new AuditRequestContext("127.0.0.1", "JUnit")
        );

        assertThat(response.skillId()).isEqualTo(11L);
        assertThat(response.action()).isEqualTo("ARCHIVE");
        assertThat(response.status()).isEqualTo("ARCHIVED");
        verify(skillGovernanceService).archiveSkill(11L, "owner-1", Map.of(7L, NamespaceRole.OWNER), "127.0.0.1", "JUnit", "cleanup");
    }

    @Test
    void submitForReview_superAdminResolvesAnotherOwnersUnpublishedVersion() {
        Namespace namespace = createNamespace(7L);
        Skill publishedSkill = createSkill(10L, "published-owner", SkillVisibility.PUBLIC, 100L);
        Skill privateSkill = createSkill(11L, "private-owner", SkillVisibility.PRIVATE, null);
        SkillVersion privateVersion = createVersion(21L, 11L, "1.0.0", SkillVersionStatus.UPLOADED);

        when(namespaceRepository.findBySlug("global")).thenReturn(Optional.of(namespace));
        when(skillRepository.findByNamespaceIdAndSlug(7L, "demo-skill"))
                .thenReturn(List.of(publishedSkill, privateSkill));
        when(skillVersionRepository.findBySkillIdAndVersion(10L, "1.0.0")).thenReturn(Optional.empty());
        when(skillVersionRepository.findBySkillIdAndVersion(11L, "1.0.0")).thenReturn(Optional.of(privateVersion));

        var response = service.submitForReview(
                "global",
                "demo-skill",
                "1.0.0",
                "PUBLIC",
                "super-admin",
                Map.of(),
                Set.of("SUPER_ADMIN"),
                new AuditRequestContext("127.0.0.1", "JUnit")
        );

        assertThat(response.skillId()).isEqualTo(11L);
        assertThat(response.versionId()).isEqualTo(21L);
        verify(skillReviewSubmitService).submitForReview(
                11L,
                21L,
                SkillVisibility.PUBLIC,
                "super-admin",
                Map.of(),
                Set.of("SUPER_ADMIN"));
    }

    @Test
    void confirmPublish_superAdminResolvesAnotherOwnersUnpublishedVersion() {
        Namespace namespace = createNamespace(7L);
        Skill privateSkill = createSkill(11L, "private-owner", SkillVisibility.PRIVATE, null);
        SkillVersion privateVersion = createVersion(21L, 11L, "1.0.0", SkillVersionStatus.UPLOADED);

        when(namespaceRepository.findBySlug("global")).thenReturn(Optional.of(namespace));
        when(skillRepository.findByNamespaceIdAndSlug(7L, "demo-skill")).thenReturn(List.of(privateSkill));
        when(skillVersionRepository.findBySkillIdAndVersion(11L, "1.0.0")).thenReturn(Optional.of(privateVersion));

        var response = service.confirmPublish(
                "global",
                "demo-skill",
                "1.0.0",
                "super-admin",
                Map.of(),
                Set.of("SUPER_ADMIN"),
                new AuditRequestContext("127.0.0.1", "JUnit")
        );

        assertThat(response.skillId()).isEqualTo(11L);
        assertThat(response.versionId()).isEqualTo(21L);
        verify(skillReviewSubmitService).confirmPublish(
                11L,
                21L,
                "super-admin",
                Map.of(),
                Set.of("SUPER_ADMIN"));
    }

    @Test
    void submitForReview_nonSuperAdminKeepsCurrentUserResolution() {
        Namespace namespace = createNamespace(7L);
        Skill ownSkill = createSkill(11L, "owner-1", SkillVisibility.PRIVATE, null);
        SkillVersion ownVersion = createVersion(21L, 11L, "1.0.0", SkillVersionStatus.UPLOADED);

        when(namespaceRepository.findBySlug("global")).thenReturn(Optional.of(namespace));
        when(skillSlugResolutionService.resolve(
                7L,
                "demo-skill",
                "owner-1",
                SkillSlugResolutionService.Preference.CURRENT_USER)).thenReturn(ownSkill);
        when(skillVersionRepository.findBySkillIdAndVersion(11L, "1.0.0")).thenReturn(Optional.of(ownVersion));

        service.submitForReview(
                "global",
                "demo-skill",
                "1.0.0",
                "PUBLIC",
                "owner-1",
                Map.of(),
                Set.of(),
                new AuditRequestContext("127.0.0.1", "JUnit")
        );

        verifyNoInteractions(skillRepository);
        verify(skillReviewSubmitService).submitForReview(
                11L,
                21L,
                SkillVisibility.PUBLIC,
                "owner-1",
                Map.of(),
                Set.of());
    }

    @Test
    void submitForReview_superAdminRejectsAmbiguousSlugAndVersion() {
        Namespace namespace = createNamespace(7L);
        Skill firstSkill = createSkill(11L, "owner-1", SkillVisibility.PRIVATE, null);
        Skill secondSkill = createSkill(12L, "owner-2", SkillVisibility.PRIVATE, null);
        SkillVersion firstVersion = createVersion(21L, 11L, "1.0.0", SkillVersionStatus.UPLOADED);
        SkillVersion secondVersion = createVersion(22L, 12L, "1.0.0", SkillVersionStatus.UPLOADED);

        when(namespaceRepository.findBySlug("global")).thenReturn(Optional.of(namespace));
        when(skillRepository.findByNamespaceIdAndSlug(7L, "demo-skill"))
                .thenReturn(List.of(firstSkill, secondSkill));
        when(skillVersionRepository.findBySkillIdAndVersion(11L, "1.0.0")).thenReturn(Optional.of(firstVersion));
        when(skillVersionRepository.findBySkillIdAndVersion(12L, "1.0.0")).thenReturn(Optional.of(secondVersion));

        assertThatThrownBy(() -> service.submitForReview(
                "global",
                "demo-skill",
                "1.0.0",
                "PUBLIC",
                "super-admin",
                Map.of(),
                Set.of("SUPER_ADMIN"),
                new AuditRequestContext("127.0.0.1", "JUnit")
        )).isInstanceOfSatisfying(DomainBadRequestException.class,
                exception -> assertThat(exception.messageCode()).isEqualTo("error.skill.resolve.ambiguous"));

        verifyNoInteractions(skillReviewSubmitService);
    }

    @Test
    void submitForReview_superAdminPrefersOwnVersionWhenMultipleSkillsMatch() {
        Namespace namespace = createNamespace(7L);
        Skill ownSkill = createSkill(11L, "super-admin", SkillVisibility.PRIVATE, null);
        Skill otherSkill = createSkill(12L, "owner-2", SkillVisibility.PRIVATE, null);
        SkillVersion ownVersion = createVersion(21L, 11L, "1.0.0", SkillVersionStatus.UPLOADED);
        SkillVersion otherVersion = createVersion(22L, 12L, "1.0.0", SkillVersionStatus.UPLOADED);

        when(namespaceRepository.findBySlug("global")).thenReturn(Optional.of(namespace));
        when(skillRepository.findByNamespaceIdAndSlug(7L, "demo-skill"))
                .thenReturn(List.of(otherSkill, ownSkill));
        when(skillVersionRepository.findBySkillIdAndVersion(11L, "1.0.0")).thenReturn(Optional.of(ownVersion));
        when(skillVersionRepository.findBySkillIdAndVersion(12L, "1.0.0")).thenReturn(Optional.of(otherVersion));

        var response = service.submitForReview(
                "global",
                "demo-skill",
                "1.0.0",
                "PUBLIC",
                "super-admin",
                Map.of(),
                Set.of("SUPER_ADMIN"),
                new AuditRequestContext("127.0.0.1", "JUnit")
        );

        assertThat(response.skillId()).isEqualTo(11L);
        assertThat(response.versionId()).isEqualTo(21L);
    }

    private Namespace createNamespace(Long id) {
        Namespace namespace = new Namespace("global", "Global", "system");
        ReflectionTestUtils.setField(namespace, "id", id);
        return namespace;
    }

    private Skill createSkill(Long id, String ownerId, SkillVisibility visibility, Long latestVersionId) {
        Skill skill = new Skill(7L, "demo-skill", ownerId, visibility);
        ReflectionTestUtils.setField(skill, "id", id);
        skill.setLatestVersionId(latestVersionId);
        return skill;
    }

    private SkillVersion createVersion(Long id,
                                       Long skillId,
                                       String version,
                                       SkillVersionStatus status) {
        SkillVersion skillVersion = new SkillVersion(skillId, version, "owner-1");
        ReflectionTestUtils.setField(skillVersion, "id", id);
        skillVersion.setStatus(status);
        return skillVersion;
    }
}
