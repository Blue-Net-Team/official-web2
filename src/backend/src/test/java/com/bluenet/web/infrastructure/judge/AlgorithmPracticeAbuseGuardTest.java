package com.bluenet.web.infrastructure.judge;

import com.bluenet.web.domain.exception.BadRequest;
import com.bluenet.web.domain.exception.DataConflict;
import com.bluenet.web.domain.exception.TooManyRequests;
import com.bluenet.web.domain.model.enumerate.AlgorithmJudgeScene;
import com.bluenet.web.domain.repository.AlgorithmJudgeJobRepository;
import com.bluenet.web.infrastructure.config.AlgorithmPracticeProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AlgorithmPracticeAbuseGuardTest {
    private StringRedisTemplate redis;
    private ValueOperations<String, String> values;
    private AlgorithmJudgeJobRepository jobs;
    private AlgorithmPracticeAbuseGuard guard;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        values = mock(ValueOperations.class);
        jobs = mock(AlgorithmJudgeJobRepository.class);
        when(redis.opsForValue()).thenReturn(values);
        AlgorithmPracticeProperties properties = new AlgorithmPracticeProperties();
        properties.setMaxSourceBytes(10);
        properties.setMaxCustomInputBytes(5);
        properties.setMaxInflight(1);
        guard = new AlgorithmPracticeAbuseGuard(redis, jobs, properties);
    }

    @Test
    void shouldRejectOversizedUtf8RequestBeforePersistence() {
        assertThatThrownBy(() -> guard.validateRequest("12345678901", null)).isInstanceOf(BadRequest.class);
        assertThatThrownBy(() -> guard.validateRequest("code", "123456")).isInstanceOf(BadRequest.class);
        verify(jobs, never()).countActiveByUserIdAndScene(any(), any());
    }

    @Test
    void shouldRejectInflightBeforePublishing() {
        when(jobs.countActiveByUserIdAndScene(7L, AlgorithmJudgeScene.PRACTICE)).thenReturn(1L);

        assertThatThrownBy(() -> guard.checkAllowed(7L, true)).isInstanceOf(DataConflict.class);
        verify(values, never()).setIfAbsent(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void shouldApplyIndependentPerUserRedisRateKeys() {
        when(values.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true, true, false);

        guard.checkAllowed(7L, true);
        guard.checkAllowed(8L, false);
        assertThatThrownBy(() -> guard.checkAllowed(7L, true)).isInstanceOf(TooManyRequests.class);

        verify(values, org.mockito.Mockito.times(2)).setIfAbsent(
                org.mockito.ArgumentMatchers.eq("algorithm:practice:rate:7:submit"),
                org.mockito.ArgumentMatchers.eq("1"),
                any(Duration.class));
        verify(values).setIfAbsent(
                org.mockito.ArgumentMatchers.eq("algorithm:practice:rate:8:run"),
                org.mockito.ArgumentMatchers.eq("1"),
                any(Duration.class));
    }
}
