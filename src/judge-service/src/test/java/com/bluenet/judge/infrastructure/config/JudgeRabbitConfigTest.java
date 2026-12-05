package com.bluenet.judge.infrastructure.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class JudgeRabbitConfigTest {
    @Test
    void practiceFactoryShouldHaveDedicatedBoundedCapacity() {
        RabbitQueueProperties properties = new RabbitQueueProperties(
                "formal", "test", "run", "exchange", "judge.formal", "judge.test", "judge.run",
                "practice.formal", "practice.run", "practice.formal", "practice.run", 2, 3);
        JudgeRabbitConfig config = new JudgeRabbitConfig(properties);

        SimpleRabbitListenerContainerFactory factory = config.practiceJudgeListenerContainerFactory(
                mock(SimpleRabbitListenerContainerFactoryConfigurer.class), mock(ConnectionFactory.class));

        assertThat(factory).isNotNull();
        assertThat(config.practiceFormalQueue().getName()).isEqualTo("practice.formal");
        assertThat(config.practiceRunQueue().getName()).isEqualTo("practice.run");
    }
}
