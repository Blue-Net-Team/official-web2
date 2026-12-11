CREATE TABLE tb_algorithm_problem (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(500) NOT NULL,
    content JSONB NOT NULL,
    scope VARCHAR(20) NOT NULL DEFAULT 'PRIVATE',
    source_problem_id BIGINT,
    created_by BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_algorithm_problem_scope CHECK (scope IN ('PRIVATE', 'BANK'))
);

CREATE INDEX idx_algorithm_problem_scope ON tb_algorithm_problem(scope);
CREATE INDEX idx_algorithm_problem_title ON tb_algorithm_problem(title);
CREATE INDEX idx_algorithm_problem_source ON tb_algorithm_problem(source_problem_id);

ALTER TABLE tb_assessment_question ADD COLUMN algorithm_problem_id BIGINT;
CREATE INDEX idx_assessment_question_problem ON tb_assessment_question(algorithm_problem_id);

INSERT INTO tb_algorithm_problem (title, content, scope, created_at, updated_at)
SELECT title, content, 'PRIVATE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM tb_assessment_question
WHERE UPPER(question_type) = 'ALGORITHM'
ORDER BY id;

CREATE TEMPORARY TABLE tmp_algorithm_problem_question_map (
    question_id BIGINT PRIMARY KEY,
    problem_id BIGINT UNIQUE NOT NULL
) ON COMMIT DROP;

INSERT INTO tmp_algorithm_problem_question_map (question_id, problem_id)
SELECT questions.id, problems.id
FROM (
    SELECT id, ROW_NUMBER() OVER (ORDER BY id) AS row_no
    FROM tb_assessment_question
    WHERE UPPER(question_type) = 'ALGORITHM'
) questions
JOIN (
    SELECT id, ROW_NUMBER() OVER (ORDER BY id) AS row_no
    FROM tb_algorithm_problem
) problems ON problems.row_no = questions.row_no;

UPDATE tb_assessment_question q
SET algorithm_problem_id = mapping.problem_id
FROM tmp_algorithm_problem_question_map mapping
WHERE q.id = mapping.question_id;

ALTER TABLE tb_judge_problem_config RENAME COLUMN question_id TO problem_id;
ALTER TABLE tb_judge_standard_solution RENAME COLUMN question_id TO problem_id;
ALTER TABLE tb_judge_test_case RENAME COLUMN question_id TO problem_id;
ALTER TABLE tb_judge_language_limit RENAME COLUMN question_id TO problem_id;

-- Drop legacy unique constraints before remapping IDs. New problem IDs can
-- temporarily equal another row's legacy question ID during this UPDATE.
ALTER TABLE tb_judge_problem_config DROP CONSTRAINT IF EXISTS uk_judge_problem_config_question;
ALTER TABLE tb_judge_language_limit DROP CONSTRAINT IF EXISTS uk_judge_language_limit_question_language;

UPDATE tb_judge_problem_config config
SET problem_id = question.algorithm_problem_id
FROM tb_assessment_question question
WHERE UPPER(question.question_type) = 'ALGORITHM'
  AND config.problem_id = question.id
  AND question.algorithm_problem_id IS NOT NULL;

UPDATE tb_judge_standard_solution solution
SET problem_id = config.problem_id
FROM tb_judge_problem_config config
WHERE solution.config_id = config.id;

UPDATE tb_judge_test_case testcase
SET problem_id = config.problem_id
FROM tb_judge_problem_config config
WHERE testcase.config_id = config.id;

UPDATE tb_judge_language_limit language_limit
SET problem_id = config.problem_id
FROM tb_judge_problem_config config
WHERE language_limit.source_config_id = config.id;

ALTER TABLE tb_judge_problem_config
    ADD CONSTRAINT uk_judge_problem_config_problem UNIQUE (problem_id);
ALTER TABLE tb_judge_language_limit
    ADD CONSTRAINT uk_judge_language_limit_problem_language UNIQUE (problem_id, language);
ALTER INDEX idx_judge_standard_solution_question RENAME TO idx_judge_standard_solution_problem;
ALTER INDEX idx_judge_test_case_question RENAME TO idx_judge_test_case_problem;
ALTER INDEX idx_judge_language_limit_confirmed RENAME TO idx_judge_language_limit_problem_confirmed;

COMMENT ON TABLE tb_algorithm_problem IS '独立算法题库题目，拥有题面与全部判题资产';
COMMENT ON COLUMN tb_algorithm_problem.scope IS '归属范围：PRIVATE/BANK';
COMMENT ON COLUMN tb_algorithm_problem.source_problem_id IS '派生来源算法题ID，不形成同步关系';
COMMENT ON COLUMN tb_assessment_question.algorithm_problem_id IS '算法题定义ID，仅ALGORITHM类型使用';
COMMENT ON COLUMN tb_judge_problem_config.problem_id IS '算法题库题目ID';
COMMENT ON COLUMN tb_judge_standard_solution.problem_id IS '算法题库题目ID';
COMMENT ON COLUMN tb_judge_test_case.problem_id IS '算法题库题目ID';
COMMENT ON COLUMN tb_judge_language_limit.problem_id IS '算法题库题目ID';
