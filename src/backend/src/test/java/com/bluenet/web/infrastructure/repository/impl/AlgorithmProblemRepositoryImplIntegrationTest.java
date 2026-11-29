package com.bluenet.web.infrastructure.repository.impl;

import com.bluenet.web.DBIntegrationTest;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.entity.AlgorithmProblemTest;
import com.bluenet.web.domain.model.entity.AssessmentQuestion;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.repository.AlgorithmProblemRepository;
import com.bluenet.web.domain.repository.AssessmentQuestionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AlgorithmProblemRepositoryImpl 集成测试")
class AlgorithmProblemRepositoryImplIntegrationTest extends DBIntegrationTest {
    @Autowired
    private AlgorithmProblemRepository problemRepository;
    @Autowired
    private AssessmentQuestionRepository questionRepository;

    @Test
    void repository_shouldPersistFilterLockAndResolveReferences() {
        AlgorithmProblem problem = AlgorithmProblem.create(
                "Repository A+B",
                AlgorithmProblemTest.validContent(),
                AlgorithmProblemScope.BANK,
                null,
                7L);
        problemRepository.save(problem);

        assertThat(problem.getId()).isNotNull();
        assertThat(problemRepository.findById(problem.getId())).get()
                .extracting(AlgorithmProblem::getTitle)
                .isEqualTo("Repository A+B");
        assertThat(problemRepository.findByIdForUpdate(problem.getId())).isPresent();
        assertThat(
                problemRepository.findBankProblems("Repository", "DRAFT", PageRequest.of(0, 10))
                        .getContent()).extracting(AlgorithmProblem::getId).contains(problem.getId());

        AssessmentQuestion reference = AssessmentQuestion.createAlgorithm(
                1001L,
                1,
                problem.getTitle(),
                problem.getId(),
                null,
                new BigDecimal("10"));
        questionRepository.save(reference);

        assertThat(problemRepository.countReferences(problem.getId())).isEqualTo(1);
        assertThat(problemRepository.findReferences(problem.getId()))
                .extracting(AssessmentQuestion::getId)
                .containsExactly(reference.getId());

        questionRepository.deleteById(reference.getId());
        problemRepository.deleteById(problem.getId());
        assertThat(problemRepository.findById(problem.getId())).isEmpty();
    }
}
