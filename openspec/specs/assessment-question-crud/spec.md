## Purpose

定义统一考核题实体的题型与内容契约、算法题和 AlgorithmProblem 的关联方式，以及考核活动和题面内容的安全边界。

## Requirements

### Requirement: Extended algorithm content model
The system SHALL allow administrators to configure algorithm content with statement content, input description, output description, constraints, examples, default run testcases, formal testcases, starter code templates, time limit, and memory limit on an `AlgorithmProblem`; an algorithm `AssessmentQuestion` SHALL obtain that content through its required `algorithmProblemId` association.

#### Scenario: Create algorithm question with extended content
- **WHEN** an administrator creates an assessment algorithm question using the new or fork mode with valid extended content
- **THEN** the system SHALL persist the content as polymorphic algorithm question JSON on a new `AlgorithmProblem` and create an associated `AssessmentQuestion` containing the assessment-specific metadata

#### Scenario: Directly reference algorithm problem
- **WHEN** an administrator creates an assessment algorithm question by referencing a `READY` algorithm problem
- **THEN** the system SHALL store only the assessment-specific question metadata and problem association and SHALL NOT duplicate algorithm content or judge assets

#### Scenario: Missing starter code
- **WHEN** an administrator creates an algorithm problem without any starter code language template
- **THEN** the system SHALL reject the request because at least one language template is required

### Requirement: Algorithm testcase categories
The system SHALL distinguish algorithm examples, default run testcases, and formal submission testcases on the associated `AlgorithmProblem`.

#### Scenario: Configure separate testcase groups
- **WHEN** an administrator configures examples, run testcases, and formal testcases with different inputs
- **THEN** the system SHALL persist each group separately on the problem and preserve their intended usage for every referencing assessment question

### Requirement: Candidate-safe algorithm content
The system SHALL return only candidate-visible algorithm content resolved from the assessment question's associated `AlgorithmProblem` to candidates and MUST NOT expose formal testcase data before a formal judgement result is available.

#### Scenario: Candidate views algorithm question before submission
- **WHEN** a candidate requests algorithm question detail before submitting
- **THEN** the system SHALL resolve the associated problem and return statement content, descriptions, constraints, examples, starter code, and limits without formal testcase expected outputs

#### Scenario: Administrator views algorithm question
- **WHEN** an administrator requests algorithm question detail
- **THEN** the system SHALL return the assessment metadata together with the full algorithm content resolved from the associated problem

### Requirement: Unified assessment question table remains authoritative for assessment activity
The system SHALL retain one `AssessmentQuestion` row for every single-choice, multiple-choice, file-upload, and algorithm question and SHALL keep answers, judge jobs, judgements, and statistics associated with that row.

#### Scenario: Create non-algorithm question
- **WHEN** an administrator creates a single-choice, multiple-choice, or file-upload question
- **THEN** the system SHALL persist its content directly on the `AssessmentQuestion` and leave `algorithmProblemId` null as before

#### Scenario: Two assessments reference the same problem
- **WHEN** two assessment questions in different assessment times reference the same `READY` problem
- **THEN** each question SHALL have its own ID, question number, score, answers, judge jobs, and judgements while sharing the problem definition

### Requirement: Assessment algorithm creation supports reference new and fork modes
The system SHALL support `REFERENCE`, `NEW`, and `FORK` creation modes for algorithm assessment questions and SHALL allow the administrator to choose bank or private scope for newly created and forked problems, defaulting to private scope.

#### Scenario: Reference ready bank problem
- **WHEN** an authorized administrator selects a ready bank problem and supplies an unused question number and score
- **THEN** the system SHALL create only the assessment question association without starting generation or benchmarking

#### Scenario: Create private problem within assessment
- **WHEN** an administrator chooses new mode and does not opt into public bank inclusion
- **THEN** the system SHALL create a private problem and its associated assessment question in `DRAFT` state

#### Scenario: Fork problem within assessment
- **WHEN** an administrator chooses fork mode and selects a source problem
- **THEN** the system SHALL create an independent draft problem with `sourceProblemId` and an associated assessment question without changing the source

### Requirement: Assessment question deletion does not delete referenced problem
The system SHALL remove only the assessment question and its permitted assessment-owned data when deleting an algorithm assessment question and SHALL NOT delete its `AlgorithmProblem` or shared judge assets.

#### Scenario: Delete one of several references
- **WHEN** an administrator deletes an assessment question whose problem is referenced by another assessment
- **THEN** the other assessment and all shared problem content, generated testcases, and limits SHALL remain usable
