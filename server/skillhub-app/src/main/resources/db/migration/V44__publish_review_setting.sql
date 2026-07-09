-- 发布审核策略设置：控制普通成员发布到团队命名空间是否需要审核。
-- 默认值 'false' 表示无须审核，适配内部使用场景。
-- 超级管理员可在平台设置中修改为 'true' 以恢复审核流程。
-- 该设置仅对非 global 命名空间生效；global 命名空间始终需要审核。

INSERT INTO platform_setting (setting_key, setting_value)
VALUES ('member_publish_review_required', 'false')
ON CONFLICT (setting_key) DO NOTHING;
