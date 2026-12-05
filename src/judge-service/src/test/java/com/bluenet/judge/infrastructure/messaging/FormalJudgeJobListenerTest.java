package com.bluenet.judge.infrastructure.messaging;

import com.bluenet.judge.application.service.workflow.FormalJudgeWorkflow;
import com.bluenet.judge.infrastructure.messaging.FormalJudgeJobListener;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class FormalJudgeJobListenerTest {
    @Test
    void practiceListenersShouldDispatchOnlyParsedJobId() {
        FormalJudgeWorkflow workflow = mock(FormalJudgeWorkflow.class);
        FormalJudgeJobListener listener = new FormalJudgeJobListener(workflow);

        listener.onPracticeFormalMessage("101");
        listener.onPracticeRunMessage("102");

        verify(workflow).handle(101L);
        verify(workflow).handle(102L);
    }
}
