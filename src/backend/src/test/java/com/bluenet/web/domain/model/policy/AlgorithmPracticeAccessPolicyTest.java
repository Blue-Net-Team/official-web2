package com.bluenet.web.domain.model.policy;

import com.bluenet.web.domain.exception.Forbidden;
import com.bluenet.web.domain.model.entity.AlgorithmPracticeSubmission;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.enumerate.JudgeCaseStatus;
import com.bluenet.web.domain.model.enumerate.PracticeProgressStatus;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import com.bluenet.web.domain.model.vo.question_content.AlgorithmContent;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlgorithmPracticeAccessPolicyTest {
    private final AlgorithmPracticeAccessPolicy policy = new AlgorithmPracticeAccessPolicy();

    @Test
    void onlyBankReadyProblemIsVisible() {
        policy.assertVisible(problem(AlgorithmProblemScope.BANK), "READY");

        assertThatThrownBy(() -> policy.assertVisible(problem(AlgorithmProblemScope.PRIVATE), "READY"))
                .isInstanceOf(Forbidden.class);
        assertThatThrownBy(() -> policy.assertVisible(problem(AlgorithmProblemScope.BANK), "DRAFT"))
                .isInstanceOf(Forbidden.class);
    }

    @Test
    void progressShouldRemainAcceptedAfterLaterFailure() {
        AlgorithmPracticeSubmission ac = submission(JudgeCaseStatus.AC, "2026-01-01T10:00:00");
        AlgorithmPracticeSubmission wa = submission(JudgeCaseStatus.WA, "2026-01-02T10:00:00");

        AlgorithmPracticeAccessPolicy.Progress progress = policy.progress(List.of(wa, ac));

        assertThat(progress.status()).isEqualTo(PracticeProgressStatus.ACCEPTED);
        assertThat(progress.firstAcceptedAt()).isEqualTo(LocalDateTime.parse("2026-01-01T10:00:00"));
        assertThat(progress.latestResultCode()).isEqualTo(JudgeCaseStatus.WA);
    }

    @Test
    void progressShouldDistinguishEmptyAndAttempted() {
        assertThat(policy.progress(List.of()).status()).isEqualTo(PracticeProgressStatus.NOT_SUBMITTED);
        assertThat(policy.progress(List.of(submission(JudgeCaseStatus.WA, "2026-01-01T10:00:00"))).status())
                .isEqualTo(PracticeProgressStatus.ATTEMPTED);
    }

    private AlgorithmProblem problem(AlgorithmProblemScope scope) {
        AlgorithmContent content = new AlgorithmContent();
        content.setStarterCode(Map.of("python", "print(1)"));
        return AlgorithmProblem.create("A+B", content, scope, null, 1L);
    }

    private AlgorithmPracticeSubmission submission(JudgeCaseStatus result, String judgedAt) {
        AlgorithmPracticeSubmission submission = AlgorithmPracticeSubmission.create(
                1L,
                2L,
                ProgrammingLanguage.PYTHON,
                "code");
        if (result == JudgeCaseStatus.AC) {
            submission.markSucceeded(result, 1, 1, null, null);
        } else {
            submission.markSucceeded(result, 0, 1, null, null);
        }
        submission.setJudgedAt(LocalDateTime.parse(judgedAt));
        return submission;
    }
}
