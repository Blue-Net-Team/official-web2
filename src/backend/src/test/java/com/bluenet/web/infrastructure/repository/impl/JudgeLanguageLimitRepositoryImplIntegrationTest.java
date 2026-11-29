package com.bluenet.web.infrastructure.repository.impl;

import com.bluenet.web.DBIntegrationTest;
import com.bluenet.web.domain.model.entity.JudgeLanguageLimit;
import com.bluenet.web.domain.model.entity.JudgeProblemConfig;
import com.bluenet.web.domain.repository.JudgeLanguageLimitRepository;
import com.bluenet.web.domain.repository.JudgeProblemConfigRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JudgeLanguageLimitRepositoryImpl 集成测试。
 */
@DisplayName("JudgeLanguageLimitRepositoryImpl 集成测试")
class JudgeLanguageLimitRepositoryImplIntegrationTest extends DBIntegrationTest {

    @Autowired
    private JudgeLanguageLimitRepository judgeLanguageLimitRepository;

    @Autowired
    private JudgeProblemConfigRepository judgeProblemConfigRepository;

    private final AtomicLong questionCounter = new AtomicLong(1000);

    private Long createConfig() {
        Long problemId = questionCounter.getAndIncrement();
        JudgeProblemConfig config = JudgeProblemConfig.create(
                problemId,
                "python",
                "generator.py",
                "hash-" + problemId,
                "cpp",
                5,
                new BigDecimal("1.5"),
                50,
                50);
        return judgeProblemConfigRepository.upsertCurrentConfig(config);
    }

    private void upsertLimit(Long problemId, Long sourceConfigId, String language, Integer timeLimitMs) {
        JudgeLanguageLimit limit = JudgeLanguageLimit.createConfirmed(
                problemId,
                language,
                timeLimitMs,
                65536,
                1024,
                sourceConfigId);
        judgeLanguageLimitRepository.upsertConfirmedLimit(limit);
    }

    @Test
    @DisplayName("upsertConfirmedLimit: 应插入已确认语言限制")
    void upsertConfirmedLimit_newLimit_shouldInsert() {
        Long configId = createConfig();
        Long problemId = configId + 100;
        upsertLimit(problemId, configId, "cpp", 1000);

        assertThat(judgeLanguageLimitRepository.existsConfirmedByProblemIdAndLanguage(problemId, "cpp")).isTrue();
    }

    @Test
    @DisplayName("upsertConfirmedLimit: 同一题目和语言应更新限制")
    void upsertConfirmedLimit_sameQuestionAndLanguage_shouldUpdate() {
        Long configId = createConfig();
        Long problemId = configId + 100;
        upsertLimit(problemId, configId, "cpp", 1000);

        upsertLimit(problemId, configId, "cpp", 2000);

        assertThat(judgeLanguageLimitRepository.existsConfirmedByProblemIdAndLanguage(problemId, "cpp")).isTrue();
    }

    @Test
    @DisplayName("findByProblemId: 应返回该题全量限制及完整字段")
    void findByProblemId_shouldReturnAllFields() {
        Long configId = createConfig();
        Long problemId = configId + 100;
        upsertLimit(problemId, configId, "python", 1200);

        List<JudgeLanguageLimit> limits = judgeLanguageLimitRepository.findByProblemId(problemId);

        assertThat(limits).hasSize(1);
        JudgeLanguageLimit limit = limits.getFirst();
        assertThat(limit.getProblemId()).isEqualTo(problemId);
        assertThat(limit.getLanguage()).isEqualTo("python");
        assertThat(limit.getTimeLimitMs()).isEqualTo(1200);
        assertThat(limit.getMemoryLimitKb()).isEqualTo(65536);
        assertThat(limit.getOutputLimitKb()).isEqualTo(1024);
        assertThat(limit.getConfirmed()).isTrue();
        assertThat(limit.getConfirmedAt()).isNotNull();
        assertThat(limit.getSourceConfigId()).isEqualTo(configId);
    }

    @Test
    @DisplayName("findByProblemId: 多语言应按语言名升序返回")
    void findByProblemId_multipleLanguages_shouldOrderByLanguage() {
        Long configId = createConfig();
        Long problemId = configId + 100;
        upsertLimit(problemId, configId, "python", 1200);
        upsertLimit(problemId, configId, "cpp", 1000);

        List<JudgeLanguageLimit> limits = judgeLanguageLimitRepository.findByProblemId(problemId);

        assertThat(limits).extracting(JudgeLanguageLimit::getLanguage).containsExactly("cpp", "python");
    }

    @Test
    @DisplayName("findByProblemId: 无限制行时应返回空列表")
    void findByProblemId_withoutLimits_shouldReturnEmptyList() {
        assertThat(judgeLanguageLimitRepository.findByProblemId(-1L)).isNotNull().isEmpty();
    }

    @Test
    @DisplayName("existsConfirmedByProblemIdAndLanguage: 应正确判断已确认限制是否存在")
    void existsConfirmedByProblemIdAndLanguage_shouldWork() {
        Long configId = createConfig();
        Long problemId = configId + 100;
        upsertLimit(problemId, configId, "java", 1000);

        assertThat(judgeLanguageLimitRepository.existsConfirmedByProblemIdAndLanguage(problemId, "java")).isTrue();
        assertThat(judgeLanguageLimitRepository.existsConfirmedByProblemIdAndLanguage(problemId, "cpp")).isFalse();
        assertThat(judgeLanguageLimitRepository.existsConfirmedByProblemIdAndLanguage(-1L, "java")).isFalse();
    }
}
