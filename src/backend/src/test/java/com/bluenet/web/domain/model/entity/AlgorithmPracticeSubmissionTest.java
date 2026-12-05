package com.bluenet.web.domain.model.entity;

import com.bluenet.web.domain.model.enumerate.JudgeCaseStatus;
import com.bluenet.web.domain.model.enumerate.JudgeJobStatus;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlgorithmPracticeSubmissionTest {

    @Test
    void createShouldPreserveIndependentSourceSnapshotWithoutScore() {
        AlgorithmPracticeSubmission submission = AlgorithmPracticeSubmission.create(
                10L,
                20L,
                ProgrammingLanguage.PYTHON,
                "print(1)");

        assertThat(submission.getId()).isNull();
        assertThat(submission.getUserId()).isEqualTo(10L);
        assertThat(submission.getProblemId()).isEqualTo(20L);
        assertThat(submission.getSourceCode()).isEqualTo("print(1)");
        assertThat(submission.getStatus()).isEqualTo(JudgeJobStatus.PENDING);
        assertThat(submission.getResultCode()).isNull();
        assertThat(submission.getJudgedAt()).isNull();
    }

    @Test
    void completeShouldStoreResultAndMetrics() {
        AlgorithmPracticeSubmission submission = AlgorithmPracticeSubmission.create(
                10L,
                20L,
                ProgrammingLanguage.CPP,
                "code");
        submission.markRunning();

        submission.markSucceeded(JudgeCaseStatus.AC, 3, 3, 25, 1024);

        assertThat(submission.getStatus()).isEqualTo(JudgeJobStatus.SUCCEEDED);
        assertThat(submission.getResultCode()).isEqualTo(JudgeCaseStatus.AC);
        assertThat(submission.getAcceptedCount()).isEqualTo(3);
        assertThat(submission.getTestcaseCount()).isEqualTo(3);
        assertThat(submission.getMaxTimeUsedMs()).isEqualTo(25);
        assertThat(submission.getMaxMemoryUsedKb()).isEqualTo(1024);
        assertThat(submission.getJudgedAt()).isNotNull();
    }

    @Test
    void completeShouldRejectInvalidCountsAndImpossibleAc() {
        AlgorithmPracticeSubmission submission = AlgorithmPracticeSubmission.create(
                10L,
                20L,
                ProgrammingLanguage.JAVA,
                "code");

        assertThatThrownBy(() -> submission.markSucceeded(JudgeCaseStatus.WA, 4, 3, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> submission.markSucceeded(JudgeCaseStatus.AC, 2, 3, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("AC");
    }

    @Test
    void createShouldRejectBlankSourceAndMissingOwnership() {
        assertThatThrownBy(
                () -> AlgorithmPracticeSubmission.create(
                        null,
                        20L,
                        ProgrammingLanguage.PYTHON,
                        "code"))
                                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                () -> AlgorithmPracticeSubmission.create(
                        10L,
                        20L,
                        ProgrammingLanguage.PYTHON,
                        " "))
                                .isInstanceOf(IllegalArgumentException.class)
                                .hasMessageContaining("源代码");
    }

    @Test
    void reviewRequiredShouldRemainTerminalWithoutResultCode() {
        AlgorithmPracticeSubmission submission = AlgorithmPracticeSubmission.create(
                10L,
                20L,
                ProgrammingLanguage.PYTHON,
                "code");

        submission.markReviewRequired("OSS missing");

        assertThat(submission.getStatus()).isEqualTo(JudgeJobStatus.FAILED_REVIEW_REQUIRED);
        assertThat(submission.getResultCode()).isNull();
        assertThat(submission.getJudgedAt()).isNotNull();
    }
}
