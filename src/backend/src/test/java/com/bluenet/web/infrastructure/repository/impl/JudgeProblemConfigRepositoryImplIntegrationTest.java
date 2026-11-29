package com.bluenet.web.infrastructure.repository.impl;

import com.bluenet.web.DBIntegrationTest;
import com.bluenet.web.domain.model.entity.JudgeProblemConfig;
import com.bluenet.web.domain.repository.JudgeProblemConfigRepository;
import com.bluenet.web.infrastructure.repository.dataobject.JudgeProblemConfigDO;
import com.bluenet.web.infrastructure.repository.mapper.JudgeProblemConfigMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JudgeProblemConfigRepositoryImpl 集成测试。
 */
@DisplayName("JudgeProblemConfigRepositoryImpl 集成测试")
class JudgeProblemConfigRepositoryImplIntegrationTest extends DBIntegrationTest {

    @Autowired
    private JudgeProblemConfigRepository judgeProblemConfigRepository;

    @Autowired
    private JudgeProblemConfigMapper judgeProblemConfigMapper;

    private final AtomicLong questionCounter = new AtomicLong(1000);

    private Long createConfig(Long problemId) {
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

    private Long nextProblemId() {
        return questionCounter.getAndIncrement();
    }

    @Test
    @DisplayName("upsertCurrentConfig: 新配置应插入并返回ID")
    void upsertCurrentConfig_newConfig_shouldInsertAndReturnId() {
        Long problemId = nextProblemId();
        Long configId = createConfig(problemId);

        assertThat(configId).isNotNull();
        JudgeProblemConfigDO dataObject = judgeProblemConfigMapper.selectById(configId);
        assertThat(dataObject).isNotNull();
        assertThat(dataObject.getProblemId()).isEqualTo(problemId);
        assertThat(dataObject.getGeneratorLanguage()).isEqualTo("python");
    }

    @Test
    @DisplayName("upsertCurrentConfig: 同一题目应更新现有配置")
    void upsertCurrentConfig_sameQuestion_shouldUpdate() {
        Long problemId = nextProblemId();
        Long firstId = createConfig(problemId);
        JudgeProblemConfig config = JudgeProblemConfig.create(
                problemId,
                "cpp",
                "generator.cpp",
                "hash-updated",
                "java",
                10,
                new BigDecimal("2.0"),
                100,
                100);

        Long updatedId = judgeProblemConfigRepository.upsertCurrentConfig(config);

        assertThat(updatedId).isEqualTo(firstId);
        JudgeProblemConfigDO updated = judgeProblemConfigMapper.selectById(firstId);
        assertThat(updated.getGeneratorLanguage()).isEqualTo("cpp");
        assertThat(updated.getBenchmarkRepeatTimes()).isEqualTo(10);
    }

    @Test
    @DisplayName("upsertCurrentConfig: 应沿用传入状态而非强制回草稿")
    void upsertCurrentConfig_shouldPersistGivenStatus() {
        Long problemId = nextProblemId();
        Long configId = createConfig(problemId);
        judgeProblemConfigRepository.markGenerating(configId);

        JudgeProblemConfig config = JudgeProblemConfig.create(
                problemId,
                "python",
                "generator.py",
                "hash-" + problemId,
                "cpp",
                5,
                new BigDecimal("1.5"),
                50,
                50,
                "READY");

        Long updatedId = judgeProblemConfigRepository.upsertCurrentConfig(config);

        assertThat(updatedId).isEqualTo(configId);
        assertThat(judgeProblemConfigMapper.selectById(configId).getStatus()).isEqualTo("READY");
    }

    @Test
    @DisplayName("findByProblemId: 存在返回配置，不存在返回空")
    void findByProblemId_shouldReturnOptional() {
        Long problemId = nextProblemId();
        Long configId = createConfig(problemId);

        Optional<JudgeProblemConfig> found = judgeProblemConfigRepository.findByProblemId(problemId);
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(configId);

        assertThat(judgeProblemConfigRepository.findByProblemId(-1L)).isEmpty();
    }

    @Test
    @DisplayName("findIdByProblemId: 应返回配置主键")
    void findIdByProblemId_shouldReturnId() {
        Long problemId = nextProblemId();
        Long configId = createConfig(problemId);

        Optional<Long> found = judgeProblemConfigRepository.findIdByProblemId(problemId);
        assertThat(found).isPresent();
        assertThat(found.get()).isEqualTo(configId);

        assertThat(judgeProblemConfigRepository.findIdByProblemId(-1L)).isEmpty();
    }

    @Test
    @DisplayName("updateManifest: 应更新 manifest 信息")
    void updateManifest_shouldUpdate() {
        Long problemId = nextProblemId();
        Long configId = createConfig(problemId);

        judgeProblemConfigRepository.updateManifest(configId, "manifest-key", "manifest-hash");

        JudgeProblemConfigDO updated = judgeProblemConfigMapper.selectById(configId);
        assertThat(updated.getManifestObjectKey()).isEqualTo("manifest-key");
        assertThat(updated.getManifestObjectHash()).isEqualTo("manifest-hash");
    }

    @Test
    @DisplayName("markGenerating: 应将配置标记为生成中")
    void markGenerating_shouldUpdateStatus() {
        Long problemId = nextProblemId();
        Long configId = createConfig(problemId);

        judgeProblemConfigRepository.markGenerating(configId);

        JudgeProblemConfigDO updated = judgeProblemConfigMapper.selectById(configId);
        assertThat(updated.getStatus()).isEqualTo("GENERATING");
    }

    @Test
    @DisplayName("deleteByProblemId: 应删除配置")
    void deleteByProblemId_shouldRemoveConfig() {
        Long problemId = nextProblemId();
        Long configId = createConfig(problemId);

        judgeProblemConfigRepository.deleteByProblemId(problemId);

        assertThat(judgeProblemConfigMapper.selectById(configId)).isNull();
    }
}
