## MODIFIED Requirements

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
