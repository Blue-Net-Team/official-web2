package com.bluenet.judge.infrastructure.repository.dataobject;

public record PracticeSubmissionResultWrite(
        Long submissionId, String status, String resultCode, int acceptedCount, int testcaseCount,
        Integer maxTimeUsedMs, Integer maxMemoryUsedKb, String statusMessage) {
}
