package com.bluenet.web.infrastructure.judge;

import com.bluenet.web.domain.model.enumerate.AlgorithmTestcaseType;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RabbitAlgorithmJudgeJobPublisher implements AlgorithmJudgeJobPublisher {
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final MeterRegistry meterRegistry;

    @Override
    public void publish(Long judgeJobId, AlgorithmTestcaseType testcaseType) {
        String routingKey = testcaseType == AlgorithmTestcaseType.FORMAL
                ? AlgorithmJudgeQueueConfig.FORMAL_JUDGE_ROUTING_KEY
                : AlgorithmJudgeQueueConfig.RUN_JUDGE_ROUTING_KEY;

        send(judgeJobId, routingKey);
    }

    @Override
    public void publishPractice(Long judgeJobId, AlgorithmTestcaseType testcaseType) {
        String routingKey = testcaseType == AlgorithmTestcaseType.FORMAL
                ? AlgorithmJudgeQueueConfig.PRACTICE_FORMAL_ROUTING_KEY
                : AlgorithmJudgeQueueConfig.PRACTICE_RUN_ROUTING_KEY;
        send(judgeJobId, routingKey);
    }

    private void send(Long judgeJobId, String routingKey) {
        String scene = routingKey.startsWith("practice.") ? "PRACTICE" : "ASSESSMENT";
        meterRegistry.counter("algorithm.judge.jobs.published", "scene", scene, "route", routingKey).increment();
        RabbitTemplate rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
        if (rabbitTemplate == null) {
            log.warn("RabbitMQ 未启用，算法判题任务仅已入库，judgeJobId={}, routingKey={}", judgeJobId, routingKey);
            return;
        }
        rabbitTemplate.convertAndSend(
                AlgorithmJudgeQueueConfig.ALGORITHM_JUDGE_EXCHANGE,
                routingKey,
                judgeJobId.toString());
    }

}
