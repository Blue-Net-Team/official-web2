## Purpose

定义登录用户公共算法题库浏览、调试运行、独立正式练习提交、个人历史、永久通过进度、可见性与判题资源治理契约。

## Requirements

### Requirement: Authenticated algorithm problem discovery
The system SHALL provide every authenticated user with an algorithm problem bank navigation entry and a paginated list containing only `BANK` problems whose judge status is `READY`.

#### Scenario: Authenticated user opens problem bank
- **WHEN** any authenticated user opens the algorithm problem bank regardless of candidate or member role
- **THEN** the system SHALL show a `PageDTO` of matching problems with title, available confirmed languages, latest personal submission, and personal progress

#### Scenario: Filter problem bank
- **WHEN** a user searches by title keyword or filters by an available language
- **THEN** the system SHALL apply BANK, READY, keyword, and language conditions in the database query before pagination

#### Scenario: Anonymous user opens problem bank
- **WHEN** an anonymous caller requests any practice API
- **THEN** the system SHALL require authentication and SHALL NOT return problem content or practice data

### Requirement: Candidate-safe practice problem detail
The system SHALL return sanitized problem statement content, examples, run content, starter code, and confirmed per-language limits for a visible practice problem without exposing administrative or formal judge configuration.

#### Scenario: Open practice detail
- **WHEN** an authenticated user requests a BANK READY problem detail
- **THEN** the system SHALL return candidate-visible content from a sanitized copy of the associated AlgorithmProblem and its confirmed language limits

#### Scenario: Practice detail contains protected data
- **WHEN** the stored AlgorithmProblem contains formal testcases or administrative judge configuration
- **THEN** the practice response MUST NOT contain formal testcases, generator source, standard solutions, benchmark configuration, usage counts, or creator administration data

### Requirement: Practice visibility follows current problem availability
The system SHALL enforce BANK and READY visibility on every practice list, detail, run, submit, submission history, submission detail, and practice job polling request.

#### Scenario: Problem changes to private
- **WHEN** a problem changes from BANK to PRIVATE after a user has practiced it
- **THEN** the user SHALL NOT access its practice detail, new run or submission, existing practice history, submission detail, or practice job result

#### Scenario: Problem is no longer ready
- **WHEN** a BANK problem has a non-READY judge status
- **THEN** the system SHALL exclude it from the practice list and reject all direct practice access

#### Scenario: Private problem remains in assessment
- **WHEN** a PRIVATE or otherwise practice-invisible problem is still referenced by an assessment
- **THEN** the existing assessment question, answers, judge jobs, judgements, and scores SHALL continue to follow assessment rules without practice visibility checks

### Requirement: Public practice remains available during assessments
The system SHALL allow practice on a BANK READY problem even when an ongoing or future assessment references that problem.

#### Scenario: Practice problem used by ongoing assessment
- **WHEN** an authenticated user formally practices a visible problem that is directly referenced by an ongoing assessment
- **THEN** the system SHALL accept and judge the practice submission without changing the assessment answer, judgement, score, or statistics

#### Scenario: Practice code reused in assessment
- **WHEN** the same user later submits equivalent code through the existing assessment submission flow
- **THEN** the assessment SHALL judge and score it independently under existing assessment rules

### Requirement: Debug runs are separate from formal practice submissions
The system SHALL provide default-run-testcase and custom-input debug execution without creating a formal PracticeSubmission, personal history entry, learning progress, assessment answer, or score.

#### Scenario: Run default debug testcase
- **WHEN** a user runs code with `DEFAULT_RUN`
- **THEN** the system SHALL create a PRACTICE run job using the problem's configured run testcases or examples and return only the current run result

#### Scenario: Run custom input
- **WHEN** a user runs code with `CUSTOM_RUN`
- **THEN** the system SHALL execute that input without expected-output correctness judgement and SHALL NOT add a submission history entry

#### Scenario: Run attempts formal testcase mode
- **WHEN** a caller submits `FORMAL` to the debug run endpoint
- **THEN** the system SHALL reject the request

### Requirement: Formal practice submission preserves every attempt
The system SHALL create a new independent PracticeSubmission for every accepted formal practice attempt and SHALL asynchronously judge it against the current READY problem assets and confirmed language limit.

#### Scenario: Submit formal practice
- **WHEN** an authenticated user submits non-empty source code in a configured language with a confirmed limit
- **THEN** the system SHALL persist a new submission and PRACTICE FORMAL job, publish only the job id to the practice route, and return submission and job identifiers

#### Scenario: Repeated practice submissions
- **WHEN** a user submits the same problem more than once
- **THEN** the system SHALL retain each source code snapshot and result as a separate attempt rather than overwriting the previous submission

#### Scenario: Practice submission does not affect assessment
- **WHEN** any formal practice job completes
- **THEN** the system SHALL update only its practice submission and case results and MUST NOT create or update AssessmentAnswer, AssessmentJudgement, assessment decisions, or assessment statistics

### Requirement: Personal practice history and result ownership
The system SHALL allow users to page through only their own formal practice submissions for a currently visible problem and inspect the source, language, result, metrics, and visible case results of their own attempts.

#### Scenario: View practice history
- **WHEN** a user opens a visible problem's submission history
- **THEN** the system SHALL return only that user's formal submissions ordered by submission time descending and exclude all debug runs

#### Scenario: View another user's submission
- **WHEN** a caller requests a submission or practice job owned by another user
- **THEN** the system SHALL deny access even if the problem is currently BANK and READY

#### Scenario: Practice formal judgement completes
- **WHEN** a formal practice job reaches a terminal judged state
- **THEN** the owner SHALL see its result code, accepted and total testcase counts, maximum time and memory when available, and the same candidate-visible failed-case details used by assessment judging

### Requirement: Accepted learning progress is persistent
The system SHALL derive personal problem progress from formal practice history and SHALL preserve `ACCEPTED` progress after any later non-AC attempt.

#### Scenario: No formal submission
- **WHEN** a user has only debug runs or no activity for a problem
- **THEN** the list SHALL show `NOT_SUBMITTED`

#### Scenario: Attempted but never accepted
- **WHEN** a user has formal submissions but none has result code AC
- **THEN** the list SHALL show `ATTEMPTED` and the latest attempt's actual result

#### Scenario: Accepted then failed again
- **WHEN** a user has an earlier AC submission and a later WA or other non-AC submission
- **THEN** the list SHALL remain `ACCEPTED`, preserve the first AC time, and independently show the latest attempt as non-AC

#### Scenario: Partial testcase success
- **WHEN** a formal practice attempt passes only part of the weighted formal testcase set
- **THEN** it SHALL NOT become ACCEPTED and SHALL NOT receive an assessment or practice score

### Requirement: Browser-local code drafts
The frontend SHALL preserve unsubmitted practice code locally by user, problem, and language and SHALL keep debug run state separate from formal submission history.

#### Scenario: Restore code draft
- **WHEN** a user reopens a problem and language with a local draft
- **THEN** the frontend SHALL restore that draft without calling a server draft API

#### Scenario: Restore code without local draft
- **WHEN** no local draft exists for the selected problem and language
- **THEN** the frontend SHALL prefer the user's latest formal submission in that language and otherwise use the problem starter code

#### Scenario: Switch languages
- **WHEN** a user edits multiple language drafts and switches between them
- **THEN** the frontend SHALL preserve each language's code independently and provide a way to clear the local draft

### Requirement: Practice workload is isolated and bounded
The system SHALL protect assessment judging from practice traffic through separate practice messaging, bounded consumer capacity, per-user rate and in-flight limits, and request size validation.

#### Scenario: Practice traffic bursts
- **WHEN** practice jobs arrive faster than the configured practice execution capacity
- **THEN** they SHALL remain within the practice route and bounded consumer allocation rather than consuming the assessment listener's reserved capacity

#### Scenario: User exceeds rate or concurrency limit
- **WHEN** a user exceeds configured run/submit frequency or in-flight task limits
- **THEN** the Backend SHALL reject the new request with a clear rate/conflict error and SHALL NOT publish another job

#### Scenario: Oversized source or custom input
- **WHEN** a request exceeds configured source-code or custom-input size limits
- **THEN** the Backend SHALL reject it before persistence or queue publication

#### Scenario: Observe practice and assessment load
- **WHEN** operators inspect judge queue and execution metrics
- **THEN** they SHALL be able to distinguish ASSESSMENT and PRACTICE traffic and task status
