package com.iflytek.skillhub.domain.namespace;

import com.iflytek.skillhub.domain.setting.PlatformSetting;
import com.iflytek.skillhub.domain.setting.PlatformSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ensures newly active users belong to the configured default namespace.
 * The default namespace slug is stored as the {@link #SETTING_KEY} platform
 * setting and falls back to {@code "global"} when missing or blank.
 */
@Service
public class DefaultNamespaceMembershipService {

    /** Platform setting key holding the default namespace slug. */
    public static final String SETTING_KEY = "default_namespace_slug";

    private static final String FALLBACK_SLUG = "global";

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

    @Transactional
    public void ensureMember(String userId) {
        Namespace namespace = namespaceRepository.findBySlug(resolveDefaultSlug())
                .orElseThrow(() -> new IllegalStateException("Missing default namespace: " + resolveDefaultSlug()));

        namespaceMemberRepository.findByNamespaceIdAndUserId(namespace.getId(), userId)
                .orElseGet(() -> namespaceMemberRepository.save(
                        new NamespaceMember(namespace.getId(), userId, NamespaceRole.MEMBER)
                ));
    }

    /**
     * Resolves the currently configured default namespace slug, falling back to
     * the built-in global namespace when the setting is absent or blank.
     */
    public String resolveDefaultSlug() {
        return platformSettingRepository.findById(SETTING_KEY)
                .map(PlatformSetting::getValue)
                .filter(slug -> slug != null && !slug.isBlank())
                .map(String::trim)
                .orElse(FALLBACK_SLUG);
    }
}
