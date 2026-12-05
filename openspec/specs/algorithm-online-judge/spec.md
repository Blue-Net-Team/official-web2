## Purpose

定义算法考核题的运行、正式提交、异步判题任务与结果契约，并明确考核题与独立 AlgorithmProblem 判题资产之间的解析和隔离关系。

## Requirements

### Requirement: Algorithm question standard input output mode
The system SHALL support algorithm questions using standard input and standard output, resolving candidate-visible content from the `AlgorithmProblem` associated with the algorithm `AssessmentQuestion`.

#### Scenario: Candidate opens algorithm question
- **WHEN** a candidate opens an algorithm question detail page
- **THEN** the system SHALL resolve the associated problem and provide candidate-visible statement content, input description, output description, constraints, examples, configured language templates, and confirmed per-language limits

### Requirement: Starter code defines allowed languages
The system SHALL treat the keys of the associated algorithm problem `starterCode` as the candidate-visible language templates and SHALL allow formal submission only for languages that also have confirmed judge language limits for that problem.

#### Scenario: Candidate submits configured language
- **WHEN** an algorithm problem has `starterCode.python` and the candidate submits language `python` with a confirmed `python` judge language limit on that problem
- **THEN** the system SHALL accept the language for validation and judging

#### Scenario: Candidate submits unconfigured language
- **WHEN** an algorithm problem only has `starterCode.python` but no confirmed `python` judge language limit
- **THEN** the system SHALL reject the formal submission because the language is not ready for judging

### Requirement: Algorithm run does not affect score
The system SHALL allow candidates to run algorithm code without creating a formal assessment judgement or changing the final answer score.

#### Scenario: Run system default testcase
- **WHEN** a candidate runs code against the algorithm question's default run testcase
- **THEN** the system SHALL execute the code and return per-case status, input, expected output, actual output, time, memory, and errors when present

#### Scenario: Run custom input
- **WHEN** a candidate runs code against custom input without expected output
- **THEN** the system SHALL return execution status, stdout, stderr, time, and memory without marking the result correct or incorrect

### Requirement: Default run testcases are separate from examples
The system SHALL allow algorithm question examples and default run testcases to be configured independently.

#### Scenario: Example differs from default run testcase
- **WHEN** an algorithm question has one example and a different default run testcase
- **THEN** the candidate-facing statement SHALL show the example while the run action SHALL execute the default run testcase

### Requirement: Algorithm submit creates asynchronous judge job
The system SHALL create an asynchronous judge job associated with the algorithm `AssessmentQuestion` when a candidate submits an algorithm answer for grading and SHALL publish only the judge job id to the queue.

#### Scenario: Submit algorithm answer
- **WHEN** a candidate submits code and a supported language for an algorithm question
- **THEN** the system SHALL save the answer against the assessment question, create a judge job with status `PENDING`, the assessment question ID, assessment time ID, and a `source_code` snapshot, publish a queue message containing the job id, and return a job id

#### Scenario: Judge worker completes job
- **WHEN** the Judge Service finishes all formal testcases resolved through the job's assessment question and associated algorithm problem
- **THEN** the system SHALL save the case results, update the job status, and create or update the automatic judgement for the original assessment answer

### Requirement: Sandbox execution
The Judge Service SHALL execute generator code, standard solution code, and candidate code in an isolated sandbox with CPU, memory, wall-clock time, process, filesystem, network, generated-file-size, and output-size limits.

#### Scenario: Code exceeds time limit
- **WHEN** candidate code runs longer than the configured language-specific time limit
- **THEN** the Judge Service SHALL terminate the execution and mark the case as time limit exceeded

#### Scenario: Code attempts network access
- **WHEN** candidate code attempts to access the network from the sandbox
- **THEN** the sandbox SHALL prevent the access

#### Scenario: Sandbox infrastructure failure
- **WHEN** the sandbox or Judge Service infrastructure fails before producing a valid candidate-code result
- **THEN** the judge job SHALL remain retryable or be flagged for operational review and SHALL NOT create an algorithm judgement result code

### Requirement: Hidden testcase failure details are visible
The system SHALL show failed hidden testcase input, expected output, and actual output to the candidate after formal submission judging completes.

#### Scenario: Hidden testcase wrong answer
- **WHEN** a submitted algorithm answer fails a hidden testcase
- **THEN** the candidate judgement result SHALL include the failed testcase input, expected output, actual output, and failure status

### Requirement: Judge result polling
The system SHALL provide a polling API for algorithm run and submit jobs through the Backend.

#### Scenario: Poll running job
- **WHEN** the frontend polls a judge job that is still running
- **THEN** the system SHALL return the current job status without final case results

#### Scenario: Poll completed job
- **WHEN** the frontend polls a completed judge job
- **THEN** the system SHALL return the final job status, case results, and judgement summary when applicable

### Requirement: Judge Service is an independent runtime
The system SHALL run formal assessment and practice algorithm judging in the independently deployed Judge Service rather than inside the Backend process, using an explicit job scene while sharing the execution runtime.

#### Scenario: Backend creates judge task
- **WHEN** the Backend accepts a formal algorithm assessment submission
- **THEN** it SHALL persist the assessment answer and an ASSESSMENT judge job, then publish the judge job id to the assessment RabbitMQ route without executing candidate code

#### Scenario: Backend creates practice judge task
- **WHEN** the Backend accepts a formal practice submission or a practice debug run
- **THEN** it SHALL persist the appropriate practice records and a PRACTICE judge job, then publish only the judge job id to the separate practice RabbitMQ route without executing candidate code

#### Scenario: Judge Service consumes judge task
- **WHEN** the Judge Service receives a judge job id
- **THEN** it SHALL load the explicit job scene and directly associated algorithm problem, load that problem's current testcases and confirmed language limits when applicable, and execute through the shared sandbox workflow

#### Scenario: Judge worker completes assessment formal job
- **WHEN** an ASSESSMENT FORMAL job completes
- **THEN** the Judge Service SHALL create or update the automatic AssessmentJudgement for the original assessment answer and SHALL NOT create a PracticeSubmission

#### Scenario: Judge worker completes practice formal job
- **WHEN** a PRACTICE FORMAL job completes
- **THEN** the Judge Service SHALL update only the associated PracticeSubmission summary and case results and SHALL NOT create an AssessmentJudgement

### Requirement: Formal judging uses OSS testcases
The Judge Service SHALL use generated testcase input and output objects owned by the job's directly associated `AlgorithmProblem` from the judge OSS bucket for both assessment and practice formal judging.

#### Scenario: Execute formal testcase from OSS
- **WHEN** the Judge Service judges an assessment or practice formal submission
- **THEN** it SHALL download each configured testcase input and expected output from the judge bucket using persisted object keys and execute the candidate code against those files

#### Scenario: Referencing assessments use identical assets
- **WHEN** candidates from two assessment questions referencing the same algorithm problem submit code
- **THEN** the Judge Service SHALL execute both jobs against the same problem testcases and confirmed limits while writing separate job results and judgements

#### Scenario: Practice and assessment use identical assets independently
- **WHEN** a practice submission and an assessment submission resolve to the same algorithm problem
- **THEN** the Judge Service SHALL execute both against the same current testcases and confirmed limits while keeping the practice submission, assessment answer, case results, and judgement business ownership isolated

#### Scenario: Missing testcase object
- **WHEN** a required testcase input or output object is missing from OSS
- **THEN** the Judge Service SHALL mark the judge job as requiring operational review and SHALL NOT create a candidate result code
