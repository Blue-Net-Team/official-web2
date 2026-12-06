-- V31 assumes these legacy constraints exist. Some long-lived dev schemas drifted
-- before V31 and do not have them, so create them before V31 drops/remaps them.
DO $$
BEGIN
    -- 多 API 副本可能同时启动；在检查与 ADD CONSTRAINT 之间串行化本兼容迁移。
    PERFORM pg_advisory_xact_lock(hashtext('bluenet:v30.1:judge-unique-constraints'));

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'tb_judge_problem_config'::regclass
          AND conname = 'uk_judge_problem_config_question'
    ) THEN
        BEGIN
            ALTER TABLE tb_judge_problem_config
                ADD CONSTRAINT uk_judge_problem_config_question UNIQUE (question_id);
        EXCEPTION
            WHEN duplicate_object THEN
                NULL;
        END;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'tb_judge_language_limit'::regclass
          AND conname = 'uk_judge_language_limit_question_language'
    ) THEN
        BEGIN
            ALTER TABLE tb_judge_language_limit
                ADD CONSTRAINT uk_judge_language_limit_question_language UNIQUE (question_id, language);
        EXCEPTION
            WHEN duplicate_object THEN
                NULL;
        END;
    END IF;
END
$$;

COMMENT ON CONSTRAINT uk_judge_problem_config_question ON tb_judge_problem_config
    IS 'V31 前旧考核题唯一约束，由 V30.1 兼容漂移 schema';
COMMENT ON CONSTRAINT uk_judge_language_limit_question_language ON tb_judge_language_limit
    IS 'V31 前旧考核题语言唯一约束，由 V30.1 兼容漂移 schema';
