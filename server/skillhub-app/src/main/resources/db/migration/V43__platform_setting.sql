-- Platform-wide key/value settings.
-- Currently stores the default namespace slug assigned to newly registered
-- or approved users (key = 'default_namespace_slug').

CREATE TABLE platform_setting (
    setting_key   VARCHAR(64)  NOT NULL PRIMARY KEY,
    setting_value VARCHAR(512) NOT NULL,
    updated_by    VARCHAR(128),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO platform_setting (setting_key, setting_value)
VALUES ('default_namespace_slug', 'global');
