package com.iflytek.skillhub.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "skillhub.registry.skill")
public record RegistrySkillProperties(
        String name,
        String description,
        String publicBaseUrl,
        String cliPackageName,
        String npmRegistryUrl
) {
}
