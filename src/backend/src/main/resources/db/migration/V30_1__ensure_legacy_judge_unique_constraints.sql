-- V31 assumes these legacy constraints exist. Support both clean legacy schemas and
-- partially completed V31 attempts where columns were renamed but the old constraints
-- had already been dropped before a later statement failed.
DO $$
DECLARE
    legacy_column TEXT;
BEGIN
    -- 已完成 V31 并形成新唯一约束的环境无需补建。
    IF EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'tb_judge_problem_config'::regclass
          AND conname = 'uk_judge_problem_config_problem'
    ) THEN
        RETURN;
    END IF;

    PERFORM pg_advisory_xact_lock(hashtext('bluenet:v30.1:judge-unique-constraints'));

    -- V31 在重命名后失败时，先恢复旧列名，确保 V31 重跑及约束补建均可执行。
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'tb_judge_problem_config'
          AND column_name = 'question_id'
    ) THEN
        ALTER TABLE tb_judge_problem_config RENAME COLUMN problem_id TO question_id;
        ALTER TABLE tb_judge_standard_solution RENAME COLUMN problem_id TO question_id;
        ALTER TABLE tb_judge_test_case RENAME COLUMN problem_id TO question_id;
        ALTER TABLE tb_judge_language_limit RENAME COLUMN problem_id TO question_id;
    END IF;

    legacy_column := CASE WHEN EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'tb_judge_problem_config'
          AND column_name = 'question_id'
    ) THEN 'question_id' ELSE 'problem_id' END;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'tb_judge_problem_config'::regclass
          AND conname = 'uk_judge_problem_config_question'
    ) THEN
        BEGIN
            EXECUTE format(
                'ALTER TABLE tb_judge_problem_config ADD CONSTRAINT '
                || 'uk_judge_problem_config_question UNIQUE (%I)', legacy_column);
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
            EXECUTE format(
                'ALTER TABLE tb_judge_language_limit ADD CONSTRAINT '
                || 'uk_judge_language_limit_question_language UNIQUE (%I, language)', legacy_column);
        EXCEPTION
            WHEN duplicate_table THEN
                NULL;
        END;
    END IF;
END
$$;
