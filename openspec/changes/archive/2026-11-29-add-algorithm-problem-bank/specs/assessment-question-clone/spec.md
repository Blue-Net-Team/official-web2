## MODIFIED Requirements

### Requirement: Clone creates an independent question definition
The system SHALL create a new question ID under the target assessment time and SHALL copy the question type, title, complete content, correct answers, score, and attachment reference without creating a synchronization link to the source question. For algorithm questions, independence SHALL be implemented by forking a new `AlgorithmProblem`; non-algorithm content SHALL continue to be copied directly.

#### Scenario: Clone a choice question
- **WHEN** an administrator clones a single-choice or multiple-choice question
- **THEN** the target SHALL contain the same statement, options, correct answer configuration, score, and attachment reference with a new question ID and the requested target question number

#### Scenario: Clone algorithm statement content
- **WHEN** an administrator clones an algorithm question
- **THEN** the target SHALL reference a new private `AlgorithmProblem` containing independent copies of the statement, input and output descriptions, constraints, examples, default run testcases, and starter code templates, with `sourceProblemId` identifying the source problem

#### Scenario: Edit source and target independently
- **WHEN** an administrator edits or deletes either the source assessment question or its clone after cloning
- **THEN** the other question's assessment metadata, associated problem, and assessment time association SHALL remain unchanged, subject to the ready-reference editing policy

### Requirement: Algorithm clone rebuilds independent draft judge configuration
When a source algorithm question has judge configuration, the system SHALL copy its generator source, standard solution sources, primary standard language, testcase generation parameters, and benchmark parameters into a new configuration for the target's forked `AlgorithmProblem` and SHALL reset that configuration to `DRAFT`.

#### Scenario: Clone configured algorithm question
- **WHEN** an administrator clones an algorithm question with complete judge source configuration
- **THEN** the target SHALL reference a new problem with a new judge configuration ID in `DRAFT`, pending benchmark state, equivalent source configuration, and no copied generated testcases or confirmed language limits

#### Scenario: Clone does not trigger generation
- **WHEN** an algorithm question clone completes
- **THEN** the system SHALL NOT automatically request test data generation, benchmarking, or resource-limit confirmation for the target problem

#### Scenario: Source algorithm question has no judge configuration
- **WHEN** an administrator clones an algorithm question without judge configuration
- **THEN** the system SHALL fork its statement into a new problem and leave the target without judge configuration

#### Scenario: Source judge source asset is missing
- **WHEN** an existing source judge configuration references a missing or empty required generator or standard solution source
- **THEN** the clone SHALL fail without creating a usable partial target configuration and SHALL NOT modify the source

### Requirement: Judge asset ownership remains isolated
The system MUST write cloned generator, standard solution, and manifest objects under the target problem's `problems/{targetProblemId}/current/` namespace and MUST NOT reference mutable judge objects owned by the source problem.

#### Scenario: Source and target content hashes match
- **WHEN** cloned generator or standard solution bytes are identical to the source bytes
- **THEN** the source and target MAY have the same content hash but MUST have different complete object keys containing their respective problem IDs

#### Scenario: Manifest identifies the target
- **WHEN** the target judge configuration is created
- **THEN** its manifest SHALL contain the target problem ID and target configuration ID rather than copied source identifiers

#### Scenario: Delete or regenerate source after cloning
- **WHEN** an administrator deletes or regenerates the source problem after cloning where those operations are permitted
- **THEN** the target problem judge source objects and configuration SHALL remain available and SHALL NOT lose files through source-owned cleanup
