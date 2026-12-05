package com.bluenet.web.infrastructure.repository.dataobject;

import com.bluenet.web.domain.model.enumerate.JudgeCaseStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AlgorithmPracticeProblemDO {
    private Long id;
    private String title;
    private String languages;
    private Long submissionCount;
    private LocalDateTime firstAcceptedAt;
    private Long latestSubmissionId;
    private JudgeCaseStatus latestResultCode;
    private LocalDateTime updatedAt;
}
