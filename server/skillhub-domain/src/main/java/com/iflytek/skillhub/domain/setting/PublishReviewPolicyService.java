package com.iflytek.skillhub.domain.setting;

import org.springframework.stereotype.Service;

/**
 * Resolves whether member-initiated publishes to team namespaces require
 * review, based on the platform-wide {@code member_publish_review_required}
 * setting.
 *
 * <p>When the setting is absent or not {@code "true"}, team namespace members
 * publish directly without review, matching the internal-use default. The
 * setting never affects {@code SUPER_ADMIN} publishes (always direct) or
 * publishes to the {@code global} namespace (always reviewed).
 */
@Service
public class PublishReviewPolicyService {

    /** Platform setting key controlling member publish review. */
    public static final String SETTING_KEY = "member_publish_review_required";

    private final PlatformSettingRepository platformSettingRepository;

    public PublishReviewPolicyService(PlatformSettingRepository platformSettingRepository) {
        this.platformSettingRepository = platformSettingRepository;
    }

    /**
     * Returns {@code true} when member publishes to team namespaces must go
     * through review. Absent or blank settings default to no review.
     */
    public boolean isMemberPublishReviewRequired() {
        return platformSettingRepository.findById(SETTING_KEY)
                .map(PlatformSetting::getValue)
                .map(String::trim)
                .map("true"::equalsIgnoreCase)
                .orElse(false);
    }
}
