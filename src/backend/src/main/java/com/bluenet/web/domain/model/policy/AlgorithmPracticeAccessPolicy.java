package com.bluenet.web.domain.model.policy;

import com.bluenet.web.domain.exception.Forbidden;
import com.bluenet.web.domain.model.entity.AlgorithmPracticeSubmission;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.enumerate.JudgeCaseStatus;
import com.bluenet.web.domain.model.enumerate.PracticeProgressStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Component
public class AlgorithmPracticeAccessPolicy {
    public void assertVisible(AlgorithmProblem problem, String judgeStatus) {
        if (problem.getScope() != AlgorithmProblemScope.BANK || !AlgorithmProblemPolicy.READY.equals(judgeStatus)) {
            throw new Forbidden("该算法题当前不可练习");
        }
    }

    public Progress progress(List<AlgorithmPracticeSubmission> latestFirst) {
        if (latestFirst == null || latestFirst.isEmpty()) {
            return new Progress(PracticeProgressStatus.NOT_SUBMITTED, null, null, null);
        }
        AlgorithmPracticeSubmission latest = latestFirst.getFirst();
        LocalDateTime firstAcceptedAt = latestFirst.stream()
                .filter(item -> item.getResultCode() == JudgeCaseStatus.AC)
                .map(AlgorithmPracticeSubmission::getJudgedAt)
                .filter(java.util.Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(null);
        PracticeProgressStatus status = latestFirst.stream()
                .anyMatch(item -> item.getResultCode() == JudgeCaseStatus.AC)
                        ? PracticeProgressStatus.ACCEPTED
                        : PracticeProgressStatus.ATTEMPTED;
        return new Progress(status, firstAcceptedAt, latest.getResultCode(), latest.getId());
    }

    public record Progress(
            PracticeProgressStatus status, LocalDateTime firstAcceptedAt,
            JudgeCaseStatus latestResultCode, Long latestSubmissionId) {
    }
}
