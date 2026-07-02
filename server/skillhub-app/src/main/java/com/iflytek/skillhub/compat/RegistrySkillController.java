package com.iflytek.skillhub.compat;

import com.iflytek.skillhub.config.RegistrySkillProperties;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RegistrySkillController {

    private final RegistrySkillProperties properties;

    public RegistrySkillController(RegistrySkillProperties properties) {
        this.properties = properties;
    }

    @GetMapping(value = "/registry/skill.md", produces = MediaType.TEXT_MARKDOWN_VALUE)
    public String registrySkill() {
        String baseUrl = stripTrailingSlash(properties.publicBaseUrl());
        String npmRegistryUrl = normalizeRegistryUrl(properties.npmRegistryUrl());
        String cliPackageName = properties.cliPackageName();
        String npmRegistryArg = npmRegistryArg(cliPackageName, npmRegistryUrl);

        return """
                ---
                name: %s
                description: %s
                ---

                # SkillHub Skills Registry

                Use this skill when you need to search, inspect, install, or publish agent skills from this company's SkillHub registry.

                ## Setup

                Install the customized SkillHub CLI package:

                ```bash
                npm i -g %s %s
                ```

                Configure the registry endpoint:

                ```bash
                skillhub config set registry %s
                ```

                ## Usage

                ```bash
                skillhub search <keyword>
                skillhub install <skill>
                skillhub publish <path>
                ```
                """.formatted(
                properties.name(),
                properties.description(),
                cliPackageName,
                npmRegistryArg,
                baseUrl
        );
    }

    private static String npmRegistryArg(String packageName, String registryUrl) {
        if (registryUrl.isBlank()) {
            return "";
        }
        String scope = packageScope(packageName);
        if (scope.isBlank()) {
            return "--registry " + registryUrl;
        }
        return "--" + scope + ":registry=" + registryUrl;
    }

    private static String packageScope(String packageName) {
        if (packageName == null || !packageName.startsWith("@")) {
            return "";
        }
        int slashIndex = packageName.indexOf('/');
        if (slashIndex <= 1) {
            return "";
        }
        return packageName.substring(0, slashIndex);
    }

    private static String stripTrailingSlash(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return value.replaceAll("/+$", "");
    }

    private static String normalizeRegistryUrl(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return value.trim();
    }
}
