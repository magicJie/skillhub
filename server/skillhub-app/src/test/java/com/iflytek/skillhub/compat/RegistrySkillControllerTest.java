package com.iflytek.skillhub.compat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "skillhub.registry.skill.cli-package-name=${SKILLHUB_CLI_PACKAGE_NAME:@company/skillhub}",
        "skillhub.registry.skill.npm-registry-url=${SKILLHUB_NPM_REGISTRY_URL:https://npm.company.test/}"
})
class RegistrySkillControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void registrySkillMd_guides_agent_to_install_custom_cli() throws Exception {
        mockMvc.perform(get("/registry/skill.md"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name: skillhub-registry")))
                .andExpect(content().string(containsString("npm i -g @company/skillhub --@company:registry=https://npm.company.test/")))
                .andExpect(content().string(containsString("skillhub config set registry https://skills.lan.bsjtech.net")));
    }
}
