## MODIFIED Requirements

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

### Requirement: Algorithm submit creates asynchronous judge job
The system SHALL create an asynchronous judge job associated with the algorithm `AssessmentQuestion` when a candidate submits an algorithm answer for grading and SHALL publish only the judge job id to the queue.

#### Scenario: Submit algorithm answer
- **WHEN** a candidate submits code and a supported language for an algorithm question
- **THEN** the system SHALL save the answer against the assessment question, create a judge job with status `PENDING`, the assessment question ID, assessment time ID, and a `source_code` snapshot, publish a queue message containing the job id, and return a job id

#### Scenario: Judge worker completes job
- **WHEN** the Judge Service finishes all formal testcases resolved through the job's assessment question and associated algorithm problem
- **THEN** the system SHALL save the case results, update the job status, and create or update the automatic judgement for the original assessment answer

### Requirement: Judge Service is an independent runtime
The system SHALL run formal algorithm judging in an independently deployed Judge Service rather than inside the Backend process.

#### Scenario: Backend creates judge task
- **WHEN** the Backend accepts a formal algorithm submission
- **THEN** it SHALL persist the answer and judge job, then publish the judge job id to RabbitMQ without executing candidate code

#### Scenario: Judge Service consumes judge task
- **WHEN** the Judge Service receives a judge job id
- **THEN** it SHALL load the job, resolve its assessment question to an algorithm problem, and load that problem's current testcases and confirmed language limits from the database before executing the candidate code

### Requirement: Formal judging uses OSS testcases
The Judge Service SHALL use generated testcase input and output objects owned by the resolved `AlgorithmProblem` from the judge OSS bucket for formal judging.

#### Scenario: Execute formal testcase from OSS
- **WHEN** the Judge Service judges a formal submission
- **THEN** it SHALL download each configured testcase input and expected output from the judge bucket using persisted object keys and execute the candidate code against those files

#### Scenario: Referencing assessments use identical assets
- **WHEN** candidates from two assessment questions referencing the same algorithm problem submit code
- **THEN** the Judge Service SHALL execute both jobs against the same problem testcases and confirmed limits while writing separate job results and judgements

#### Scenario: Missing testcase object
- **WHEN** a required testcase input or output object is missing from OSS
- **THEN** the Judge Service SHALL mark the judge job as requiring operational review and SHALL NOT create a candidate result code
