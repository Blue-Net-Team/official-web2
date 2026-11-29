package com.bluenet.web.domain.model.entity;

import com.bluenet.web.domain.exception.BadRequest;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.vo.question_content.AlgorithmContent;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor(access = AccessLevel.PRIVATE)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class AlgorithmProblem {
    private Long id;
    private String title;
    private AlgorithmContent content;
    private AlgorithmProblemScope scope;
    private Long sourceProblemId;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static AlgorithmProblem create(
            String title,
            AlgorithmContent content,
            AlgorithmProblemScope scope,
            Long sourceProblemId,
            Long createdBy) {
        validate(title, content, scope);
        return new AlgorithmProblem(null, title.trim(), content, scope, sourceProblemId, createdBy, null, null);
    }

    public static AlgorithmProblem reconstruct(
            Long id,
            String title,
            AlgorithmContent content,
            AlgorithmProblemScope scope,
            Long sourceProblemId,
            Long createdBy,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {
        validate(title, content, scope);
        return new AlgorithmProblem(id, title, content, scope, sourceProblemId, createdBy, createdAt, updatedAt);
    }

    public void updateContent(String title, AlgorithmContent content) {
        validate(title, content, scope);
        this.title = title.trim();
        this.content = content;
    }

    public void changeScope(AlgorithmProblemScope scope) {
        if (scope == null) {
            throw new BadRequest("算法题归属范围不能为空");
        }
        this.scope = scope;
    }

    public AlgorithmProblem fork(AlgorithmProblemScope targetScope, Long createdBy) {
        return create(title, content.deepCopy(), targetScope, id, createdBy);
    }

    public String judgeStatus(String configuredStatus) {
        return configuredStatus == null || configuredStatus.isBlank() ? "DRAFT" : configuredStatus;
    }

    private static void validate(String title, AlgorithmContent content, AlgorithmProblemScope scope) {
        if (title == null || title.isBlank()) {
            throw new BadRequest("算法题标题不能为空");
        }
        if (content == null) {
            throw new BadRequest("算法题内容不能为空");
        }
        if (content.getStarterCode() == null || content.getStarterCode().isEmpty()) {
            throw new BadRequest("算法题至少需要一个语言模板");
        }
        if (scope == null) {
            throw new BadRequest("算法题归属范围不能为空");
        }
    }
}
