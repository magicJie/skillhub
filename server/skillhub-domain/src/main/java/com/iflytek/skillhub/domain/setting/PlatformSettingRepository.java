package com.iflytek.skillhub.domain.setting;

import java.util.Optional;

/**
 * Domain repository contract for platform-wide settings.
 */
public interface PlatformSettingRepository {
    Optional<PlatformSetting> findById(String key);
    PlatformSetting save(PlatformSetting setting);
}
