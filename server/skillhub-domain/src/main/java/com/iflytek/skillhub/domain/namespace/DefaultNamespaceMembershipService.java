package com.iflytek.skillhub.domain.namespace;

import com.iflytek.skillhub.domain.setting.PlatformSetting;
import com.iflytek.skillhub.domain.setting.PlatformSettingRepository;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ensures newly active users belong to the configured default namespace.
 * The default namespace slug is stored as the {@link #SETTING_KEY} platform
 * setting. The global namespace must not be used as the default membership
 * target because it is an immutable system namespace; when the setting is
 * absent or blank the service skips auto-enrollment instead of falling back
 * to global.
 */
@Service
public class DefaultNamespaceMembershipService {

    private static final Logger log = LoggerFactory.getLogger(DefaultNamespaceMembershipService.class);

    /** Platform setting key holding the default namespace slug. */
    public static final String SETTING_KEY = "default_namespace_slug";

    private final PlatformSettingRepository platformSettingRepository;
    private final NamespaceRepository namespaceRepository;
    private final NamespaceMemberRepository namespaceMemberRepository;

    public DefaultNamespaceMembershipService(PlatformSettingRepository platformSettingRepository,
                                              NamespaceRepository namespaceRepository,
                                              NamespaceMemberRepository namespaceMemberRepository) {
        this.platformSettingRepository = platformSettingRepository;
        this.namespaceRepository = namespaceRepository;
        this.namespaceMemberRepository = namespaceMemberRepository;
    }

    /**
     * Ensures the user is a member of the configured default namespace.
     * If no default namespace is configured (or it resolves to the global
     * namespace), this method is a no-op.
     */
    @Transactional
    public void ensureMember(String userId) {
        Optional<String> slugOpt = resolveDefaultSlug();
        if (slugOpt.isEmpty()) {
            log.debug("No default namespace configured, skipping auto-enrollment for user {}", userId);
            return;
        }

        String slug = slugOpt.get();
        Namespace namespace = namespaceRepository.findBySlug(slug)
                .orElseThrow(() -> new IllegalStateException("Missing default namespace: " + slug));

        namespaceMemberRepository.findByNamespaceIdAndUserId(namespace.getId(), userId)
                .orElseGet(() -> namespaceMemberRepository.save(
                        new NamespaceMember(namespace.getId(), userId, NamespaceRole.MEMBER)
                ));
    }

    /**
     * Resolves the currently configured default namespace slug.
     * Returns empty when the setting is absent, blank, or points to the
     * global namespace (which must not be used as a default membership target).
     */
    public Optional<String> resolveDefaultSlug() {
        return platformSettingRepository.findById(SETTING_KEY)
                .map(PlatformSetting::getValue)
                .filter(slug -> slug != null && !slug.isBlank())
                .map(String::trim)
                .filter(slug -> !"global".equals(slug));
    }
}
