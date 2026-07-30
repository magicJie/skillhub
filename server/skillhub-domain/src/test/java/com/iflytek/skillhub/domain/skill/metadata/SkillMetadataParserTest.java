package com.iflytek.skillhub.domain.skill.metadata;

import com.iflytek.skillhub.domain.shared.exception.DomainBadRequestException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SkillMetadataParserTest {

    private final SkillMetadataParser parser = new SkillMetadataParser();

    @Test
    void testParseStandardFrontmatterAndBody() {
        String content = """
            ---
            name: test-skill
            description: A test skill
            version: 1.0.0
            ---
            # Test Skill

            This is the body content.
            """;

        SkillMetadata metadata = parser.parse(content);

        assertEquals("test-skill", metadata.name());
        assertEquals("A test skill", metadata.description());
        assertEquals("1.0.0", metadata.version());
        assertTrue(metadata.body().contains("# Test Skill"));
        assertTrue(metadata.body().contains("This is the body content."));
    }

    @Test
    void testExtensionFieldsPreservedInFrontmatter() {
        String content = """
            ---
            name: extended-skill
            description: Skill with extra fields
            version: 2.0.0
            author: John Doe
            tags:
              - ai
              - automation
            custom_field: custom_value
            ---
            Body content here.
            """;

        SkillMetadata metadata = parser.parse(content);

        assertEquals("extended-skill", metadata.name());
        assertEquals("Skill with extra fields", metadata.description());
        assertEquals("2.0.0", metadata.version());
        assertEquals("John Doe", metadata.frontmatter().get("author"));
        assertEquals("custom_value", metadata.frontmatter().get("custom_field"));
        assertNotNull(metadata.frontmatter().get("tags"));
    }

    @Test
    void testThrowsWhenNoFrontmatter() {
        String content = "# Just a markdown file without frontmatter";

        DomainBadRequestException exception = assertThrows(
            DomainBadRequestException.class,
            () -> parser.parse(content)
        );
        assertEquals("error.skill.metadata.frontmatter.missingStart", exception.messageCode());
    }

    @Test
    void testThrowsWhenMissingName() {
        String content = """
            ---
            description: Missing name field
            version: 1.0.0
            ---
            Body
            """;

        DomainBadRequestException exception = assertThrows(
            DomainBadRequestException.class,
            () -> parser.parse(content)
        );
        assertEquals("error.skill.metadata.requiredField.missing", exception.messageCode());
        assertEquals("name", exception.messageArgs()[0]);
    }

    @Test
    void testThrowsWhenMissingDescription() {
        String content = """
            ---
            name: test-skill
            version: 1.0.0
            ---
            Body
            """;

        DomainBadRequestException exception = assertThrows(
            DomainBadRequestException.class,
            () -> parser.parse(content)
        );
        assertEquals("error.skill.metadata.requiredField.missing", exception.messageCode());
        assertEquals("description", exception.messageArgs()[0]);
    }

    @Test
    void testAllowsMissingVersion() {
        String content = """
            ---
            name: test-skill
            description: Test description
            ---
            Body
            """;

        SkillMetadata metadata = parser.parse(content);

        assertEquals("test-skill", metadata.name());
        assertEquals("Test description", metadata.description());
        assertNull(metadata.version());
    }

    @Test
    void testReadsVersionFromStandardMetadataField() {
        String content = """
            ---
            name: test-skill
            description: Test description
            metadata:
              version: 2.1.0
            ---
            Body
            """;

        SkillMetadata metadata = parser.parse(content);

        assertEquals("2.1.0", metadata.version());
        assertEquals("2.1.0", nestedMetadata(metadata).get("version"));
    }

    @Test
    void testStandardVersionTakesPrecedenceOverLegacyVersion() {
        String content = """
            ---
            name: test-skill
            description: Test description
            version: 1.0.0
            metadata:
              version: 2.0.0
            ---
            Body
            """;

        SkillMetadata metadata = parser.parse(content);

        assertEquals("2.0.0", metadata.version());
        assertEquals("1.0.0", metadata.frontmatter().get("version"));
    }

    @Test
    void testBlankStandardVersionFallsBackToLegacyVersion() {
        String content = """
            ---
            name: test-skill
            description: Test description
            version: 1.0.0
            metadata:
              version: ""
            ---
            Body
            """;

        SkillMetadata metadata = parser.parse(content);

        assertEquals("1.0.0", metadata.version());
    }

    @Test
    void testRewriteVersionPreservesStandardStyle() {
        SkillMetadata metadata = parser.parse(parser.rewriteVersion("""
            ---
            name: test-skill
            description: Test description
            metadata:
              version: 1.0.0
            ---
            Body
            """, "1.1.0"));

        assertFalse(metadata.frontmatter().containsKey("version"));
        assertEquals("1.1.0", nestedMetadata(metadata).get("version"));
    }

    @Test
    void testRewriteVersionPreservesLegacyStyle() {
        SkillMetadata metadata = parser.parse(parser.rewriteVersion("""
            ---
            name: test-skill
            description: Test description
            version: 1.0.0
            ---
            Body
            """, "1.1.0"));

        assertEquals("1.1.0", metadata.frontmatter().get("version"));
        assertFalse(metadata.frontmatter().containsKey("metadata"));
    }

    @Test
    void testRewriteVersionSynchronizesBothStyles() {
        SkillMetadata metadata = parser.parse(parser.rewriteVersion("""
            ---
            name: test-skill
            description: Test description
            version: 1.0.0
            metadata:
              version: 1.0.0
            ---
            Body
            """, "1.1.0"));

        assertEquals("1.1.0", metadata.frontmatter().get("version"));
        assertEquals("1.1.0", nestedMetadata(metadata).get("version"));
    }

    @Test
    void testRewriteVersionAddsStandardStyleWhenVersionIsMissing() {
        SkillMetadata metadata = parser.parse(parser.rewriteVersion("""
            ---
            name: test-skill
            description: Test description
            ---
            Body
            """, "1.1.0"));

        assertFalse(metadata.frontmatter().containsKey("version"));
        assertEquals("1.1.0", nestedMetadata(metadata).get("version"));
    }

    @Test
    void testRewriteVersionFallsBackToLegacyStyleWhenMetadataIsNotAMap() {
        SkillMetadata metadata = parser.parse(parser.rewriteVersion("""
            ---
            name: test-skill
            description: Test description
            metadata: external-value
            ---
            Body
            """, "1.1.0"));

        assertEquals("external-value", metadata.frontmatter().get("metadata"));
        assertEquals("1.1.0", metadata.frontmatter().get("version"));
    }

    @Test
    void testFallsBackToLooseFrontmatterParsingWhenYamlSyntaxIsNotStrict() {
        String content = """
            ---
            name: test-skill
            description: [unclosed bracket
            version: 1.0.0
            ---
            Body
            """;

        SkillMetadata metadata = parser.parse(content);

        assertEquals("test-skill", metadata.name());
        assertEquals("[unclosed bracket", metadata.description());
        assertEquals("1.0.0", metadata.version());
    }

    @Test
    void testAllowsColonInDescriptionWithoutStrictYamlQuoting() {
        String content = """
            ---
            name: clawdbot
            description: Send messages from Clawdbot via the discord tool: send messages, react, post or edit
            version: 1.0.0
            ---
            Body
            """;

        SkillMetadata metadata = parser.parse(content);

        assertEquals("clawdbot", metadata.name());
        assertEquals("Send messages from Clawdbot via the discord tool: send messages, react, post or edit", metadata.description());
        assertEquals("1.0.0", metadata.version());
    }

    @Test
    void testThrowsWhenNoClosingDelimiter() {
        String content = """
            ---
            name: test-skill
            description: No closing delimiter
            version: 1.0.0
            """;

        DomainBadRequestException exception = assertThrows(
            DomainBadRequestException.class,
            () -> parser.parse(content)
        );
        assertEquals("error.skill.metadata.frontmatter.missingEnd", exception.messageCode());
    }

    @SuppressWarnings("unchecked")
    private Map<Object, Object> nestedMetadata(SkillMetadata metadata) {
        return (Map<Object, Object>) metadata.frontmatter().get("metadata");
    }
}
