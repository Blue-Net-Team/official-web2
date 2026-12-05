package com.bluenet.web.infrastructure.repository.converter;

import com.bluenet.web.domain.model.entity.AlgorithmPracticeSubmission;
import com.bluenet.web.infrastructure.repository.dataobject.AlgorithmPracticeSubmissionDO;
import org.springframework.stereotype.Component;

@Component
public class AlgorithmPracticeSubmissionRepositoryConverter {
    public AlgorithmPracticeSubmissionDO toDataObject(AlgorithmPracticeSubmission entity) {
        return AlgorithmPracticeSubmissionDO.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .problemId(entity.getProblemId())
                .language(entity.getLanguage())
                .sourceCode(entity.getSourceCode())
                .status(entity.getStatus())
                .resultCode(entity.getResultCode())
                .acceptedCount(entity.getAcceptedCount())
                .testcaseCount(entity.getTestcaseCount())
                .maxTimeUsedMs(entity.getMaxTimeUsedMs())
                .maxMemoryUsedKb(entity.getMaxMemoryUsedKb())
                .statusMessage(entity.getStatusMessage())
                .judgedAt(entity.getJudgedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    public AlgorithmPracticeSubmission toEntity(AlgorithmPracticeSubmissionDO data) {
        if (data == null)
            return null;
        return AlgorithmPracticeSubmission.reconstruct(
                data.getId(),
                data.getUserId(),
                data.getProblemId(),
                data.getLanguage(),
                data.getSourceCode(),
                data.getStatus(),
                data.getResultCode(),
                data.getAcceptedCount(),
                data.getTestcaseCount(),
                data.getMaxTimeUsedMs(),
                data.getMaxMemoryUsedKb(),
                data.getStatusMessage(),
                data.getJudgedAt(),
                data.getCreatedAt(),
                data.getUpdatedAt());
    }
}
