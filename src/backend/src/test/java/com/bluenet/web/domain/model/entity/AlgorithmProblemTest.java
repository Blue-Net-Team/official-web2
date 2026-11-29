package com.bluenet.web.domain.model.entity;

import com.bluenet.web.domain.exception.BadRequest;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.vo.question_content.AlgorithmContent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AlgorithmProblem 领域实体测试")
public class AlgorithmProblemTest {

    @Test
    @DisplayName("create: 应创建私有题并保留创建人")
    void create_shouldCreatePrivateProblem() {
        AlgorithmProblem problem = AlgorithmProblem
                .create("A+B", validContent(), AlgorithmProblemScope.PRIVATE, null, 7L);

        assertThat(problem.getId()).isNull();
        assertThat(problem.getTitle()).isEqualTo("A+B");
        assertThat(problem.getScope()).isEqualTo(AlgorithmProblemScope.PRIVATE);
        assertThat(problem.getSourceProblemId()).isNull();
        assertThat(problem.getCreatedBy()).isEqualTo(7L);
        assertThat(problem.judgeStatus(null)).isEqualTo("DRAFT");
    }

    @Test
    @DisplayName("create: 应支持公共题库范围并保留实际判题状态")
    void create_shouldSupportBankScopeAndActualJudgeStatus() {
        AlgorithmProblem problem = AlgorithmProblem.create("A+B", validContent(), AlgorithmProblemScope.BANK, null, 7L);

        assertThat(problem.getScope()).isEqualTo(AlgorithmProblemScope.BANK);
        assertThat(problem.judgeStatus("READY")).isEqualTo("READY");
    }

    @Test
    @DisplayName("create: 缺少语言模板或标题时应拒绝")
    void create_shouldRejectInvalidContent() {
        AlgorithmContent content = validContent();
        content.setStarterCode(Map.of());

        assertThatThrownBy(() -> AlgorithmProblem.create("A+B", content, AlgorithmProblemScope.PRIVATE, null, 7L))
                .isInstanceOf(BadRequest.class)
                .hasMessageContaining("语言模板");
        assertThatThrownBy(() -> AlgorithmProblem.create(" ", validContent(), AlgorithmProblemScope.PRIVATE, null, 7L))
                .isInstanceOf(BadRequest.class)
                .hasMessageContaining("标题");
    }

    @Test
    @DisplayName("fork: 应深拷贝内容、记录来源并使用目标范围")
    void fork_shouldDeepCopyAndRecordSource() {
        AlgorithmProblem source = AlgorithmProblem.reconstruct(
                11L,
                "A+B",
                validContent(),
                AlgorithmProblemScope.BANK,
                null,
                7L,
                null,
                null);

        AlgorithmProblem fork = source.fork(AlgorithmProblemScope.PRIVATE, 8L);

        assertThat(fork.getId()).isNull();
        assertThat(fork.getSourceProblemId()).isEqualTo(11L);
        assertThat(fork.getScope()).isEqualTo(AlgorithmProblemScope.PRIVATE);
        assertThat(fork.getCreatedBy()).isEqualTo(8L);
        assertThat(fork.getContent()).isNotSameAs(source.getContent());
        assertThat(fork.getContent().getStarterCode()).isNotSameAs(source.getContent().getStarterCode());
        fork.getContent().getStarterCode().put("python", "changed");
        assertThat(source.getContent().getStarterCode().get("python")).isEqualTo("print(1)");
    }

    @Test
    @DisplayName("updateContent: 应更新标题与完整内容")
    void updateContent_shouldReplaceDefinition() {
        AlgorithmProblem problem = AlgorithmProblem
                .create("A+B", validContent(), AlgorithmProblemScope.PRIVATE, null, 7L);
        AlgorithmContent replacement = validContent();
        replacement.setContent("计算两数之差");

        problem.updateContent("A-B", replacement);

        assertThat(problem.getTitle()).isEqualTo("A-B");
        assertThat(problem.getContent()).isSameAs(replacement);
    }

    @Test
    @DisplayName("changeScope: 仅改变题库归属")
    void changeScope_shouldOnlyChangeScope() {
        AlgorithmProblem problem = AlgorithmProblem
                .create("A+B", validContent(), AlgorithmProblemScope.PRIVATE, null, 7L);
        AlgorithmContent original = problem.getContent();

        problem.changeScope(AlgorithmProblemScope.BANK);

        assertThat(problem.getScope()).isEqualTo(AlgorithmProblemScope.BANK);
        assertThat(problem.getContent()).isSameAs(original);
    }

    public static AlgorithmContent validContent() {
        AlgorithmContent content = new AlgorithmContent();
        content.setContent("计算两数之和");
        content.setStarterCode(new HashMap<>(Map.of("python", "print(1)")));
        return content;
    }
}
