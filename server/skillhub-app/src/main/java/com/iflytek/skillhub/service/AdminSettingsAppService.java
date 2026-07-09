package com.iflytek.skillhub.service;

import com.iflytek.skillhub.domain.audit.AuditLogService;
import com.iflytek.skillhub.domain.namespace.DefaultNamespaceMembershipService;
import com.iflytek.skillhub.domain.namespace.Namespace;
import com.iflytek.skillhub.domain.namespace.NamespaceMember;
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
import com.iflytek.skillhub.dto.DefaultNamespaceSettingResponse;
import com.iflytek.skillhub.dto.NamespaceResponse;
import com.iflytek.skillhub.dto.PublishReviewSettingResponse;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Administrative platform settings: manages the default namespace assigned to
 * newly registered or approved users, and supports backfilling existing active
 * users into the configured default namespace.
 */
@Service
public class AdminSettingsAppService {

    private static final int BACKFILL_PAGE_SIZE = 500;

    private final PlatformSettingRepository platformSettingRepository;
    private final NamespaceRepository namespaceRepository;
    private final NamespaceMemberRepository namespaceMemberRepository;
    private final UserAccountRepository userAccountRepository;
    private final DefaultNamespaceMembershipService defaultNamespaceMembershipService;
    private final PublishReviewPolicyService publishReviewPolicyService;
    private final AuditLogService auditLogService;

    public AdminSettingsAppService(PlatformSettingRepository platformSettingRepository,
                                   NamespaceRepository namespaceRepository,
                                   NamespaceMemberRepository namespaceMemberRepository,
                                   UserAccountRepository userAccountRepository,
                                   DefaultNamespaceMembershipService defaultNamespaceMembershipService,
                                   PublishReviewPolicyService publishReviewPolicyService,
                                   AuditLogService auditLogService) {
        this.platformSettingRepository = platformSettingRepository;
        this.namespaceRepository = namespaceRepository;
        this.namespaceMemberRepository = namespaceMemberRepository;
        this.userAccountRepository = userAccountRepository;
        this.defaultNamespaceMembershipService = defaultNamespaceMembershipService;
        this.publishReviewPolicyService = publishReviewPolicyService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public DefaultNamespaceSettingResponse getDefaultNamespace() {
        String slug = defaultNamespaceMembershipService.resolveDefaultSlug()
                .orElseThrow(() -> new DomainBadRequestException(
                        "error.admin.settings.defaultNamespace.notConfigured"));
        Namespace namespace = namespaceRepository.findBySlug(slug)
                .orElseThrow(() -> new DomainBadRequestException(
                        "error.admin.settings.defaultNamespace.notFound", slug));
        return toResponse(namespace);
    }

    /**
     * Lists all active team namespaces eligible to be configured as the default.
     * The built-in global namespace is excluded because it is immutable and not
     * meant to be used as a default membership target.
     */
    @Transactional(readOnly = true)
    public List<NamespaceResponse> listEligibleNamespaces() {
        return namespaceRepository.findByStatus(NamespaceStatus.ACTIVE,
                        PageRequest.of(0, 200, Sort.by(Sort.Direction.ASC, "slug")))
                .stream()
                .filter(ns -> ns.getType() != NamespaceType.GLOBAL)
                .map(NamespaceResponse::from)
                .toList();
    }

    @Transactional
    public DefaultNamespaceSettingResponse updateDefaultNamespace(String slug,
                                                                    String userId,
                                                                    AuditRequestContext auditContext) {
        String normalizedSlug = slug == null ? "" : slug.trim();
        Namespace namespace = namespaceRepository.findBySlug(normalizedSlug)
                .orElseThrow(() -> new DomainBadRequestException(
                        "error.admin.settings.defaultNamespace.notFound", normalizedSlug));
        if (namespace.getStatus() != NamespaceStatus.ACTIVE) {
            throw new DomainBadRequestException(
                    "error.admin.settings.defaultNamespace.inactive", normalizedSlug);
        }
        if (namespace.getType() == NamespaceType.GLOBAL) {
            throw new DomainBadRequestException(
                    "error.admin.settings.defaultNamespace.globalNotAllowed", normalizedSlug);
        }

        String previousSlug = defaultNamespaceMembershipService.resolveDefaultSlug().orElse(null);
        PlatformSetting setting = platformSettingRepository
                .findById(DefaultNamespaceMembershipService.SETTING_KEY)
                .orElseGet(() -> new PlatformSetting(
                        DefaultNamespaceMembershipService.SETTING_KEY, normalizedSlug));
        setting.setValue(normalizedSlug);
        setting.setUpdatedBy(userId);
        platformSettingRepository.save(setting);

        recordAudit(userId, auditContext, "PLATFORM_SETTING_UPDATE",
                "{\"from\":\"" + previousSlug + "\",\"to\":\"" + normalizedSlug + "\"}");

        return toResponse(namespace);
    }

    @Transactional
    public DefaultNamespaceBackfillResponse backfill(String userId, AuditRequestContext auditContext) {
        String slug = defaultNamespaceMembershipService.resolveDefaultSlug()
                .orElseThrow(() -> new DomainBadRequestException(
                        "error.admin.settings.defaultNamespace.notConfigured"));
        Namespace namespace = namespaceRepository
                .findBySlug(slug)
                .orElseThrow(() -> new DomainBadRequestException(
                        "error.admin.settings.defaultNamespace.notFound", slug));

        int totalProcessed = 0;
        int createdCount = 0;
        int existingCount = 0;

        int pageNumber = 0;
        Page<UserAccount> page;
        do {
            Pageable pageable = PageRequest.of(pageNumber, BACKFILL_PAGE_SIZE);
            page = userAccountRepository.search(null, UserStatus.ACTIVE, pageable);
            for (UserAccount user : page.getContent()) {
                totalProcessed++;
                boolean alreadyMember = namespaceMemberRepository
                        .findByNamespaceIdAndUserId(namespace.getId(), user.getId())
                        .isPresent();
                if (alreadyMember) {
                    existingCount++;
                } else {
                    namespaceMemberRepository.save(
                            new NamespaceMember(namespace.getId(), user.getId(), NamespaceRole.MEMBER));
                    createdCount++;
                }
            }
            pageNumber++;
        } while (!page.isLast());

        recordAudit(userId, auditContext, "PLATFORM_SETTING_BACKFILL",
                "{\"namespace\":\"" + namespace.getSlug() + "\",\"created\":"
                        + createdCount + ",\"existing\":" + existingCount
                        + ",\"total\":" + totalProcessed + "}");

        return new DefaultNamespaceBackfillResponse(totalProcessed, createdCount, existingCount);
    }

    private DefaultNamespaceSettingResponse toResponse(Namespace namespace) {
        return new DefaultNamespaceSettingResponse(
                namespace.getSlug(),
                namespace.getDisplayName(),
                namespace.getStatus(),
                namespace.getType(),
                namespace.getDescription(),
                namespace.getUpdatedAt()
        );
    }

    @Transactional(readOnly = true)
    public PublishReviewSettingResponse getPublishReviewSetting() {
        PlatformSetting setting = platformSettingRepository
                .findById(PublishReviewPolicyService.SETTING_KEY)
                .orElse(null);
        boolean reviewRequired = publishReviewPolicyService.isMemberPublishReviewRequired();
        return new PublishReviewSettingResponse(
                reviewRequired,
                setting != null ? setting.getUpdatedAt() : null);
    }

    @Transactional
    public PublishReviewSettingResponse updatePublishReviewSetting(boolean reviewRequired,
                                                                    String userId,
                                                                    AuditRequestContext auditContext) {
        String value = String.valueOf(reviewRequired);
        PlatformSetting setting = platformSettingRepository
                .findById(PublishReviewPolicyService.SETTING_KEY)
                .orElseGet(() -> new PlatformSetting(
                        PublishReviewPolicyService.SETTING_KEY, value));
        setting.setValue(value);
        setting.setUpdatedBy(userId);
        platformSettingRepository.save(setting);

        recordAudit(userId, auditContext, "PLATFORM_SETTING_UPDATE",
                "{\"key\":\"" + PublishReviewPolicyService.SETTING_KEY
                        + "\",\"value\":\"" + value + "\"}");

        return new PublishReviewSettingResponse(reviewRequired, setting.getUpdatedAt());
    }

    private void recordAudit(String userId,
                             AuditRequestContext auditContext,
                             String action,
                             String detailJson) {
        auditLogService.record(
                userId,
                action,
                "PLATFORM_SETTING",
                null,
                MDC.get("requestId"),
                auditContext != null ? auditContext.clientIp() : null,
                auditContext != null ? auditContext.userAgent() : null,
                detailJson
        );
    }
}
