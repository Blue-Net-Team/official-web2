## Purpose

定义算法题判题测试数据的生成、存储与替换契约：判题资产隔离在判题专用 bucket，由 Judge Service 在沙箱内运行 generator 与标准解生成输入与期望输出，并把生成的用例集合作为唯一当前配置替换旧版本；数据变更后 benchmark 据此推导各语言资源限制。

## Requirements

### Requirement: Judge test data assets use isolated OSS storage
The system SHALL store algorithm problem generator files, standard solution files, generated manifest files, generated test inputs, generated expected outputs, and optional judge logs in a dedicated judge OSS bucket on the same OSS service used by the main application, and that bucket is not directly accessible to candidates.

#### Scenario: Store uploaded generator and standard solutions
- **WHEN** an administrator uploads a generator and standard solutions for an algorithm problem
- **THEN** the system SHALL store those files under the judge bucket using the shared OSS connection and persist their problem-owned object keys and hashes in the database

#### Scenario: Candidate cannot access judge bucket
- **WHEN** a candidate requests a judge test data object directly or through normal business file APIs
- **THEN** the system SHALL deny access to the judge bucket object

### Requirement: Backend generates manifest from admin configuration
The system SHALL generate the test data manifest from administrator-provided algorithm problem generator metadata, standard solution metadata, testcase configuration, and benchmark configuration.

#### Scenario: Generate manifest for testcase configuration
- **WHEN** an administrator submits generator metadata, standard solutions, testcase categories, generator arguments, weights, hidden flags, sample flags, and benchmark settings for a problem
- **THEN** the Backend SHALL generate a manifest containing the problem and configuration IDs, store it in the judge bucket, and persist the manifest object key

#### Scenario: Reject incomplete test data configuration
- **WHEN** an administrator attempts to generate a manifest without a generator, at least one standard solution, or at least one testcase configuration
- **THEN** the system SHALL reject the request with a validation error

### Requirement: Testcase categories are recorded
The system SHALL allow each testcase configuration to record a category describing the purpose of the testcase.

#### Scenario: Configure common testcase categories
- **WHEN** an administrator configures testcases for an algorithm question
- **THEN** the system SHALL allow categories including `SAMPLE`, `NORMAL`, `EDGE`, `EMPTY`, `MINIMUM`, `MAXIMUM`, `LARGE`, `RANDOM`, `WORST_CASE`, `SPECIAL`, and `REGRESSION`

#### Scenario: Persist testcase generation metadata
- **WHEN** the system creates a testcase record
- **THEN** it SHALL persist the testcase number, name, category, group name, generator arguments, input object key, output object key, weight, hidden flag, and sample flag

### Requirement: Judge Service generates test input and expected output
The Judge Service SHALL generate formal testcase input files for an `AlgorithmProblem` by running the configured generator in the sandbox and SHALL generate expected output files by running a configured standard solution in the sandbox.

#### Scenario: Generate input output pair
- **WHEN** the Judge Service processes a test data generation task
- **THEN** it SHALL run the generator once per configured testcase, upload each generated input to the judge bucket under the problem namespace, run the standard solution against that input, upload the expected output, and persist problem-owned testcase records

#### Scenario: Generator fails
- **WHEN** the generator fails, exceeds resource limits, or produces invalid output for any testcase
- **THEN** the system SHALL mark the problem test data configuration as failed and SHALL NOT publish the generated testcase set

#### Scenario: Standard solution fails while generating output
- **WHEN** the standard solution fails, exceeds resource limits, or produces no valid expected output for any generated input
- **THEN** the system SHALL mark the problem test data configuration as failed and SHALL NOT publish the generated testcase set

### Requirement: Standard solutions derive per-language limits
The system SHALL derive suggested per-language time and memory limits for an `AlgorithmProblem` by benchmarking each configured language standard solution in the Judge Service environment.

#### Scenario: Benchmark standard solution
- **WHEN** test inputs and expected outputs have been generated for a problem
- **THEN** the Judge Service SHALL run each configured language standard solution across the generated testcase set multiple times and record p95 time, max time, peak memory, and suggested resource limits

#### Scenario: Persist confirmed language limits
- **WHEN** an administrator confirms benchmark-derived language limits for a problem
- **THEN** the system SHALL persist final time, memory, and output limits for each supported language and use those limits for every referencing assessment's formal judging

#### Scenario: Unsupported language has no limit
- **WHEN** a language has no confirmed language limit for the algorithm problem
- **THEN** the system SHALL reject formal submissions in that language

### Requirement: Test data updates replace current configuration
The system SHALL maintain only the current test data configuration for each `AlgorithmProblem` and SHALL replace current testcase records and language limits when new test data is published for an editable problem. Because testcase object keys are content addressed, a regeneration that produces unchanged content yields the same object keys as the previous generation; the system MUST clear the previous generation's testcase objects before generating, so that the objects written during the current generation are never the ones removed.

#### Scenario: Publish replacement test data
- **WHEN** an administrator publishes newly generated test data for an editable problem
- **THEN** the system SHALL replace the current problem configuration, testcase records, and language limits for that problem

#### Scenario: Rejudge uses latest data
- **WHEN** an existing submission for an editable, non-referenced problem is rejudged after test data has been replaced
- **THEN** the system SHALL use the latest published testcases and language limits

#### Scenario: Ready referenced problem cannot replace data
- **WHEN** an administrator requests test data generation for a `READY` problem referenced by an assessment question
- **THEN** the system SHALL reject the request and preserve the shared testcase records and objects for all referencing assessments

#### Scenario: Regenerate with unchanged generator content
- **WHEN** an administrator triggers test data generation again for an editable problem and the generator source and `generatorArgs` are unchanged so that the generated inputs and expected outputs are byte identical to the previous generation
- **THEN** the system SHALL remove the previous generation's testcase objects before running the generator, SHALL write the current generation's input and output objects afterwards, and the benchmark step SHALL read those objects successfully

#### Scenario: Testcase object removal precedes object writes
- **WHEN** the system processes a test data generation task for a configuration that already has testcase records
- **THEN** every removal of a previous testcase object SHALL occur before any object write performed by that same task

#### Scenario: Generation failure supersedes previous assets
- **WHEN** the generator or the standard solution fails, times out, or exceeds resource limits during a regeneration for an editable problem
- **THEN** the system SHALL mark the test data configuration as failed and SHALL NOT restore the previous generation's testcase assets, so that a failed regeneration always leaves the configuration in a failed state rather than falling back to the earlier testcase set

#### Scenario: Object removal failure does not abort generation
- **WHEN** removing a previous testcase object fails for any reason
- **THEN** the system SHALL log the failure and continue the generation task instead of failing the configuration

### Requirement: Direct assessment reference reuses ready problem assets
The system SHALL reuse a `READY` problem's generated test data, benchmark results, and confirmed language limits for every direct assessment reference and SHALL NOT copy or regenerate those assets during reference creation.

#### Scenario: Reference ready problem in two assessments
- **WHEN** an authorized administrator references the same ready problem from two assessment questions
- **THEN** both questions SHALL resolve to the same judge configuration, generated testcase records, and language limits without any new generation task

### Requirement: Persisted legacy object keys remain readable after migration
The system SHALL treat judge object keys as persisted asset locations and SHALL continue reading pre-migration `questions/{questionId}/current/` objects after their owner is converted to an `AlgorithmProblem`.

#### Scenario: Judge migrated problem with legacy assets
- **WHEN** a migrated private problem has generated testcase records containing legacy question-owned object keys
- **THEN** the Judge Service SHALL download those objects successfully without requiring object relocation or key rewriting
