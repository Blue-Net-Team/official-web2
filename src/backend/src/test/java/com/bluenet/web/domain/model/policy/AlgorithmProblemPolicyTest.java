package com.bluenet.web.domain.model.policy;

import com.bluenet.web.domain.exception.DataConflict;
import com.bluenet.web.domain.model.entity.AlgorithmProblemTest;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AlgorithmProblem 引用与生命周期策略测试")
class AlgorithmProblemPolicyTest {

    private final AlgorithmProblemPolicy policy = new AlgorithmProblemPolicy();

    @Test
    @DisplayName("已被引用的 READY 题不得修改或再生成")
    void assertEditable_shouldRejectReadyReferencedProblem() {
        AlgorithmProblem problem = problem(AlgorithmProblemScope.BANK);

        assertThatThrownBy(() -> policy.assertEditable(problem, "READY", 1))
                .isInstanceOf(DataConflict.class)
                .hasMessageContaining("派生");
    }

    @ParameterizedTest
    @ValueSource(strings = { "DRAFT", "FAILED", "GENERATING", "GENERATED", "BENCHMARKING" })
    @DisplayName("非 READY 的考核关联题应继续配置")
    void assertEditable_shouldAllowNonReadyReferencedProblem(String status) {
        AlgorithmProblem problem = problem(AlgorithmProblemScope.PRIVATE);

        assertThatCode(() -> policy.assertEditable(problem, status, 1)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("未被引用的 READY 题可编辑")
    void assertEditable_shouldAllowUnreferencedReadyProblem() {
        assertThatCode(() -> policy.assertEditable(problem(AlgorithmProblemScope.BANK), "READY", 0))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("只有 READY 公共题可直接引用")
    void assertDirectlyReferenceable_shouldRequireReadyBankProblem() {
        assertThatCode(() -> policy.assertDirectlyReferenceable(problem(AlgorithmProblemScope.BANK), "READY"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> policy.assertDirectlyReferenceable(problem(AlgorithmProblemScope.BANK), "DRAFT"))
                .isInstanceOf(DataConflict.class);
        assertThatThrownBy(() -> policy.assertDirectlyReferenceable(problem(AlgorithmProblemScope.PRIVATE), "READY"))
                .isInstanceOf(DataConflict.class);
    }

    @Test
    @DisplayName("被引用题不得删除，未引用题可删除")
    void assertDeletable_shouldRejectReferencedProblem() {
        assertThatThrownBy(() -> policy.assertDeletable(problem(AlgorithmProblemScope.BANK), 1))
                .isInstanceOf(DataConflict.class)
                .hasMessageContaining("引用");
        assertThatCode(() -> policy.assertDeletable(problem(AlgorithmProblemScope.PRIVATE), 0))
                .doesNotThrowAnyException();
    }

    private AlgorithmProblem problem(AlgorithmProblemScope scope) {
        return AlgorithmProblem.create("A+B", AlgorithmProblemTest.validContent(), scope, null, 7L);
    }
}
