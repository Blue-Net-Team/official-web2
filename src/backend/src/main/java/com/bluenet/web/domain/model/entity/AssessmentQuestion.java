package com.bluenet.web.domain.model.entity;

import com.bluenet.web.domain.exception.BadRequest;
import com.bluenet.web.domain.model.enumerate.QuestionType;
import com.bluenet.web.domain.model.vo.question_content.QuestionContent;
import lombok.AccessLevel;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class AssessmentQuestion {
    private Long id;
    private Long assessmentTimeId;
    private Integer questionNo;
    private QuestionType questionType;
    private String title;
    private QuestionContent content;
    private Long attachmentId;
    private BigDecimal score;
    /** 算法题定义标识；仅 ALGORITHM 类型使用。 */
    private Long algorithmProblemId;

    private AssessmentQuestion(Long id, Long assessmentTimeId, Integer questionNo,
            QuestionType questionType, String title, QuestionContent content,
            Long attachmentId, BigDecimal score, Long algorithmProblemId) {
        this.id = id;
        this.assessmentTimeId = assessmentTimeId;
        this.questionNo = questionNo;
        this.questionType = questionType;
        this.title = title;
        this.content = content;
        this.attachmentId = attachmentId;
        this.score = score;
        this.algorithmProblemId = algorithmProblemId;
    }

    public static AssessmentQuestion create(Long assessmentTimeId, Integer questionNo,
            QuestionType questionType, String title,
            QuestionContent content, Long attachmentId,
            BigDecimal score) {
        return create(assessmentTimeId, questionNo, questionType, title, content, attachmentId, score, null);
    }

    public static AssessmentQuestion create(Long assessmentTimeId, Integer questionNo,
            QuestionType questionType, String title,
            QuestionContent content, Long attachmentId,
            BigDecimal score, Long algorithmProblemId) {
        validateProblemAssociation(questionType, algorithmProblemId);
        return new AssessmentQuestion(null, assessmentTimeId, questionNo, questionType,
                title, content, attachmentId, score, algorithmProblemId);
    }

    public static AssessmentQuestion createAlgorithm(Long assessmentTimeId, Integer questionNo,
            String title, Long algorithmProblemId, Long attachmentId, BigDecimal score) {
        return create(
                assessmentTimeId,
                questionNo,
                QuestionType.ALGORITHM,
                title,
                null,
                attachmentId,
                score,
                algorithmProblemId);
    }

    public static AssessmentQuestion reconstruct(Long id, Long assessmentTimeId,
            Integer questionNo, QuestionType questionType,
            String title, QuestionContent content,
            Long attachmentId, BigDecimal score) {
        return reconstruct(
                id,
                assessmentTimeId,
                questionNo,
                questionType,
                title,
                content,
                attachmentId,
                score,
                null);
    }

    public static AssessmentQuestion reconstruct(Long id, Long assessmentTimeId,
            Integer questionNo, QuestionType questionType,
            String title, QuestionContent content,
            Long attachmentId, BigDecimal score, Long algorithmProblemId) {
        return new AssessmentQuestion(id, assessmentTimeId, questionNo, questionType,
                title, content, attachmentId, score, algorithmProblemId);
    }

    public void update(Integer questionNo, QuestionType questionType, String title,
            QuestionContent content, Long attachmentId, BigDecimal score) {
        if (questionNo != null) {
            this.questionNo = questionNo;
        }
        if (questionType != null) {
            this.questionType = questionType;
        }
        if (title != null) {
            this.title = title;
        }
        if (content != null) {
            this.content = content;
        }
        if (attachmentId != null) {
            this.attachmentId = attachmentId;
        }
        if (score != null) {
            this.score = score;
        }
    }

    private static void validateProblemAssociation(QuestionType questionType, Long algorithmProblemId) {
        if (questionType == QuestionType.ALGORITHM && algorithmProblemId == null) {
            throw new BadRequest("算法题必须关联算法题库题目");
        }
        if (questionType != QuestionType.ALGORITHM && algorithmProblemId != null) {
            throw new BadRequest("非算法题不能关联算法题库题目");
        }
    }
}
