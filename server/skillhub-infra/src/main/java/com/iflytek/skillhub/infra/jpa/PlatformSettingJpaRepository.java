package com.iflytek.skillhub.infra.jpa;

import com.iflytek.skillhub.domain.setting.PlatformSetting;
import com.iflytek.skillhub.domain.setting.PlatformSettingRepository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * JPA-backed repository for platform-wide settings, fulfilling the domain
 * {@link PlatformSettingRepository} contract.
 */
@Repository
public interface PlatformSettingJpaRepository
        extends JpaRepository<PlatformSetting, String>, PlatformSettingRepository {
    Optional<PlatformSetting> findById(String key);
}
