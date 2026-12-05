package com.bluenet.web.infrastructure.judge;

import com.bluenet.web.domain.model.enumerate.AlgorithmTestcaseType;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RabbitAlgorithmJudgeJobPublisherTest {
    @Test
    void shouldKeepAssessmentRouteAndPublishOnlyPracticeJobIdWithSceneMetric() {
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        ObjectProvider<RabbitTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(rabbit);
        SimpleMeterRegistry meters = new SimpleMeterRegistry();
        RabbitAlgorithmJudgeJobPublisher publisher = new RabbitAlgorithmJudgeJobPublisher(provider, meters);

        publisher.publish(10L, AlgorithmTestcaseType.FORMAL);
        publisher.publishPractice(20L, AlgorithmTestcaseType.CUSTOM_RUN);

        verify(rabbit).convertAndSend("algorithm.judge", "judge.formal", "10");
        verify(rabbit).convertAndSend("algorithm.judge", "practice.run", "20");
        assertThat(
                meters.get("algorithm.judge.jobs.published")
                        .tags("scene", "PRACTICE", "route", "practice.run")
                        .counter()
                        .count()).isEqualTo(1);
    }
}
