## MODIFIED Requirements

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
