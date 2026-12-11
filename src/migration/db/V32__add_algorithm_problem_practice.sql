CREATE TABLE tb_algorithm_practice_submission (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    problem_id BIGINT NOT NULL,
    language VARCHAR(50) NOT NULL,
    source_code TEXT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    result_code VARCHAR(50),
    accepted_count INTEGER NOT NULL DEFAULT 0,
    testcase_count INTEGER NOT NULL DEFAULT 0,
    max_time_used_ms INTEGER,
    max_memory_used_kb INTEGER,
    status_message TEXT,
    judged_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_practice_submission_status CHECK (
        status IN ('PENDING', 'RUNNING', 'RETRYING', 'SUCCEEDED', 'FAILED_REVIEW_REQUIRED')),
    CONSTRAINT ck_practice_submission_result CHECK (
        result_code IS NULL OR result_code IN ('AC', 'WA', 'TLE', 'RE', 'CE', 'MLE')),
    CONSTRAINT ck_practice_submission_counts CHECK (
        accepted_count >= 0 AND testcase_count >= 0 AND accepted_count <= testcase_count)
);

CREATE INDEX idx_practice_submission_user_problem_time
    ON tb_algorithm_practice_submission(user_id, problem_id, created_at DESC, id DESC);
CREATE INDEX idx_practice_submission_user_problem_result
    ON tb_algorithm_practice_submission(user_id, problem_id, result_code, judged_at);
CREATE INDEX idx_practice_submission_problem ON tb_algorithm_practice_submission(problem_id);

ALTER TABLE tb_algorithm_judge_job ADD COLUMN scene VARCHAR(20);
ALTER TABLE tb_algorithm_judge_job ADD COLUMN problem_id BIGINT;
ALTER TABLE tb_algorithm_judge_job ADD COLUMN practice_submission_id BIGINT;

UPDATE tb_algorithm_judge_job SET scene = 'ASSESSMENT';
UPDATE tb_algorithm_judge_job job
SET problem_id = question.algorithm_problem_id
FROM tb_assessment_question question
WHERE question.id = job.question_id AND question.algorithm_problem_id IS NOT NULL;

ALTER TABLE tb_algorithm_judge_job ALTER COLUMN scene SET NOT NULL;
ALTER TABLE tb_algorithm_judge_job ALTER COLUMN question_id DROP NOT NULL;
ALTER TABLE tb_algorithm_judge_job ALTER COLUMN assessment_time_id DROP NOT NULL;

ALTER TABLE tb_algorithm_judge_job
    ADD CONSTRAINT ck_algorithm_judge_job_scene CHECK (scene IN ('ASSESSMENT', 'PRACTICE')),
    ADD CONSTRAINT ck_algorithm_judge_job_assessment_fields CHECK (
        scene <> 'ASSESSMENT' OR (question_id IS NOT NULL AND assessment_time_id IS NOT NULL
            AND practice_submission_id IS NULL)),
    ADD CONSTRAINT ck_algorithm_judge_job_practice_fields CHECK (
        scene <> 'PRACTICE' OR (problem_id IS NOT NULL AND answer_id IS NULL
            AND question_id IS NULL AND assessment_time_id IS NULL)),
    ADD CONSTRAINT ck_algorithm_judge_job_practice_submission CHECK (
        scene <> 'PRACTICE' OR ((testcase_type = 'FORMAL') = (practice_submission_id IS NOT NULL)));

CREATE INDEX idx_algorithm_judge_job_scene_status ON tb_algorithm_judge_job(scene, status);
CREATE INDEX idx_algorithm_judge_job_practice_problem_status
    ON tb_algorithm_judge_job(problem_id, status) WHERE scene = 'PRACTICE';
CREATE INDEX idx_algorithm_judge_job_practice_submission
    ON tb_algorithm_judge_job(practice_submission_id) WHERE practice_submission_id IS NOT NULL;
CREATE INDEX idx_algorithm_judge_job_problem ON tb_algorithm_judge_job(problem_id);

COMMENT ON TABLE tb_algorithm_practice_submission IS '算法练习正式提交，每次尝试独立保存，不属于考核答案或成绩';
COMMENT ON COLUMN tb_algorithm_practice_submission.result_code IS '练习判题结果：AC/WA/TLE/RE/CE/MLE，基础设施异常时为空';
COMMENT ON COLUMN tb_algorithm_judge_job.scene IS '判题业务场景：ASSESSMENT/PRACTICE';
COMMENT ON COLUMN tb_algorithm_judge_job.problem_id IS '直接关联的算法题ID；历史孤立考核任务允许为空';
COMMENT ON COLUMN tb_algorithm_judge_job.practice_submission_id IS '正式练习提交ID，调试运行为空';
