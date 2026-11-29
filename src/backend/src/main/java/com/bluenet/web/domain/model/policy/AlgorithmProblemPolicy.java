package com.bluenet.web.domain.model.policy;

import com.bluenet.web.domain.exception.DataConflict;
import com.bluenet.web.domain.model.entity.AlgorithmProblem;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import org.springframework.stereotype.Component;

@Component
public class AlgorithmProblemPolicy {
    public static final String READY = "READY";

    public void assertEditable(AlgorithmProblem problem, String judgeStatus, long referenceCount) {
        if (referenceCount > 0 && READY.equals(problem.judgeStatus(judgeStatus))) {
            throw new DataConflict("已被考核引用的 READY 算法题不可原地修改，请派生新题");
        }
    }

    public void assertDirectlyReferenceable(AlgorithmProblem problem, String judgeStatus) {
        if (problem.getScope() != AlgorithmProblemScope.BANK) {
            throw new DataConflict("只有公共题库算法题可直接引用");
        }
        if (!READY.equals(problem.judgeStatus(judgeStatus))) {
            throw new DataConflict("只有 READY 状态的算法题可直接引用");
        }
    }

    public void assertDeletable(AlgorithmProblem problem, long referenceCount) {
        if (referenceCount > 0) {
            throw new DataConflict("算法题已被考核引用，不能删除");
        }
    }
}
