-- V31 assumes these legacy constraints exist. Some long-lived dev schemas drifted
-- before V31 and do not have them, so create them before V31 drops/remaps them.
DO $$
BEGIN
    -- V31 已完成时旧列已重命名，前置兼容迁移无需执行。
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'tb_judge_problem_config'
          AND column_name = 'question_id'
    ) THEN
        RETURN;
    END IF;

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
            WHEN duplicate_table THEN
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
            WHEN duplicate_table THEN
                NULL;
        END;
    END IF;
END
$$;
