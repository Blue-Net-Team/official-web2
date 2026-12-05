## Purpose

定义独立算法题库的题面与判题资产所有权、公共/私有范围、READY 生命周期、考核引用锁定、派生和历史数据迁移规则。

## Requirements

### Requirement: Independent algorithm problem aggregate
The system SHALL manage every algorithm question definition as an `AlgorithmProblem` containing its title, complete algorithm content, optional source problem reference, and scope, with all judge configuration and generated judge assets owned by that problem rather than by an assessment question.

#### Scenario: Create algorithm problem
- **WHEN** an authorized administrator creates an algorithm problem with valid algorithm content and selects private or bank scope
- **THEN** the system SHALL persist an independent problem and initialize its judge lifecycle as `DRAFT` without creating an assessment question implicitly

#### Scenario: Algorithm problem owns complete judge definition
- **WHEN** an administrator saves generator source, standard solutions, testcase configuration, benchmark parameters, or language limits
- **THEN** the system SHALL associate those records and generated assets with the `AlgorithmProblem` ID

### Requirement: Problem scope does not change judge lifecycle
The system SHALL support `PRIVATE` and `BANK` scopes and SHALL treat scope as management and practice visibility independently of the judge configuration status.

#### Scenario: Include ready private problem in public bank
- **WHEN** an authorized administrator includes a `READY` private problem in the public bank
- **THEN** the system SHALL change its scope to `BANK` without regenerating test data, benchmarking, changing language limits, or affecting existing assessment references

#### Scenario: Draft problem in public bank
- **WHEN** an administrator creates or edits a bank-scoped problem before judging is ready
- **THEN** the system SHALL show its actual judge status in management views and SHALL NOT offer it for direct assessment reference or candidate practice

#### Scenario: Ready bank problem is visible for practice
- **WHEN** an authenticated user opens the candidate problem bank
- **THEN** the system SHALL include BANK READY problems regardless of whether an ongoing or future assessment references them

#### Scenario: Private problem hides candidate practice history
- **WHEN** an administrator changes a problem from BANK to PRIVATE after practice submissions exist
- **THEN** the system SHALL hide its candidate detail, new practice operations, and all candidate practice history while retaining existing assessment runtime behavior

### Requirement: Problem uses existing judge lifecycle
The system SHALL use `DRAFT`, `GENERATING`, `GENERATED`, `BENCHMARKING`, `READY`, and `FAILED` as the algorithm problem judge lifecycle and SHALL allow only `READY` problems to be selected for new direct assessment references.

#### Scenario: Ready bank problem is selectable
- **WHEN** an administrator opens the assessment problem selector and a bank problem has status `READY`
- **THEN** the selector SHALL include that problem with its title and available language information

#### Scenario: Non-ready problem is not selectable
- **WHEN** a bank problem has no judge configuration or has status `DRAFT`, `GENERATING`, `GENERATED`, `BENCHMARKING`, or `FAILED`
- **THEN** the direct-reference creation operation SHALL reject it and the selector SHALL NOT present it as an available choice

### Requirement: Ready referenced problems are immutable
The system MUST NOT modify the title, algorithm content, judge source configuration, generated test data, benchmark results, or confirmed language limits of a `READY` problem referenced by at least one assessment question; the system SHALL provide a fork operation instead.

#### Scenario: Edit ready referenced problem
- **WHEN** an administrator attempts to update content or regenerate judge data for a `READY` problem referenced by any assessment question
- **THEN** the system SHALL reject the operation without changing the problem or its assets and SHALL indicate that a fork is required

#### Scenario: Complete configuration for new assessment-owned draft
- **WHEN** an assessment question owns a newly created or forked problem that is still `DRAFT` or `FAILED`
- **THEN** the system SHALL allow the existing editing, generation, benchmark, and retry workflows until the problem becomes `READY`

#### Scenario: Change scope of ready referenced problem
- **WHEN** an authorized administrator changes only the scope of a referenced `READY` problem
- **THEN** the system SHALL allow the scope change without modifying judge content or assets

### Requirement: Fork creates independent draft problem
The system SHALL fork an algorithm problem by copying its title, algorithm content, generator and standard solution sources, primary standard language, testcase generation parameters, and benchmark parameters into a new problem with a selected scope and a recorded `sourceProblemId`.

#### Scenario: Fork ready referenced problem
- **WHEN** an administrator forks a `READY` referenced problem and chooses private scope
- **THEN** the system SHALL create a new private `DRAFT` problem with equivalent source configuration and SHALL NOT copy generated testcases, benchmark results, or confirmed language limits

#### Scenario: Fork does not trigger generation
- **WHEN** a fork completes
- **THEN** the system SHALL NOT automatically generate test data, benchmark solutions, or confirm language limits for the new problem

#### Scenario: Source remains unchanged
- **WHEN** an administrator edits, generates, or deletes a fork after creation
- **THEN** the source problem, its assessment references, and its judge assets SHALL remain unchanged

### Requirement: Problem references are visible and deletion is protected
The system SHALL provide the assessment usages of an algorithm problem and MUST NOT physically delete a problem referenced by any assessment question; practice submissions SHALL NOT count as assessment references or prevent deletion of an otherwise unreferenced problem.

#### Scenario: View problem usages
- **WHEN** an administrator requests the usage list for a problem
- **THEN** the system SHALL return each referencing assessment question with its assessment time, question number, and score without including practice submissions as assessment usages

#### Scenario: Delete referenced problem
- **WHEN** an administrator attempts to delete a problem with one or more assessment references
- **THEN** the system SHALL reject deletion and preserve all problem content, judge assets, assessment runtime data, and practice data

#### Scenario: Delete unreferenced problem with completed practice history
- **WHEN** an administrator confirms deletion of a problem with no assessment references and no active practice jobs
- **THEN** the system SHALL physically delete its practice case results, practice judge jobs, practice submissions, judge configuration, owned judge objects, and problem record in one application deletion workflow without affecting other problems or any assessment data

#### Scenario: Delete problem with active practice job
- **WHEN** an administrator attempts to delete an otherwise unreferenced problem while its practice job is PENDING, RUNNING, or RETRYING
- **THEN** the system SHALL temporarily reject deletion with a conflict and allow retry after the job reaches a terminal state

#### Scenario: Delete unreferenced problem
- **WHEN** an administrator deletes an unreferenced problem without practice activity
- **THEN** the system SHALL remove its configuration and owned judge objects without affecting objects owned by any other problem

### Requirement: Problem bank administration
The system SHALL provide authorized administrators with paginated problem bank management, keyword and status filtering, problem detail, creation, editing, forking, scope management, and usage inspection through the standard administrative UI and API conventions.

#### Scenario: Filter problem bank
- **WHEN** an administrator filters the bank by title keyword and judge status
- **THEN** the system SHALL return a `PageDTO` containing only matching bank-scoped problems and their current judge statuses

#### Scenario: Unauthorized problem management
- **WHEN** a caller lacks the required problem management permission
- **THEN** the system SHALL deny the mutation and SHALL NOT change problem data or judge assets

### Requirement: Existing algorithm questions migrate to private problems
The system SHALL convert every pre-existing algorithm `AssessmentQuestion` into an independently owned `AlgorithmProblem`, preserve its complete algorithm content and judge assets, and set the converted problem scope to `PRIVATE` without changing candidate runtime data.

#### Scenario: Migrate existing ready assessment algorithm question
- **WHEN** migration processes an existing algorithm assessment question with generated test data and confirmed limits
- **THEN** it SHALL create a private problem, associate the original assessment question with it, transfer judge ownership to the problem, and preserve the original judge status and object keys

#### Scenario: Preserve existing assessment activity
- **WHEN** migration completes
- **THEN** every pre-existing answer, judge job, judgement, comment, statistic, assessment session, and score SHALL remain associated with its original IDs and values

#### Scenario: Existing problems require manual bank inclusion
- **WHEN** an administrator opens the public bank immediately after migration
- **THEN** migrated problems SHALL NOT appear until an authorized administrator explicitly changes their scope to `BANK`
