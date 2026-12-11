-- Repair partial V31 schemas without modifying applied V30.1. Handles both clean legacy
-- schemas and V31 attempts that renamed columns or dropped old unique constraints.
DO $$
DECLARE
    legacy_column TEXT;
BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'tb_judge_problem_config'::regclass
          AND conname = 'uk_judge_problem_config_problem'
    ) THEN
        RETURN;
    END IF;

    PERFORM pg_advisory_xact_lock(hashtext('bluenet:v30.2:repair-partial-v31'));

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

    legacy_column := 'question_id';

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
