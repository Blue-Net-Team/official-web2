package com.bluenet.web.infrastructure.judge;

import com.bluenet.web.domain.exception.BadRequest;
import com.bluenet.web.domain.exception.DataConflict;
import com.bluenet.web.domain.exception.TooManyRequests;
import com.bluenet.web.domain.model.enumerate.AlgorithmJudgeScene;
import com.bluenet.web.domain.repository.AlgorithmJudgeJobRepository;
import com.bluenet.web.infrastructure.config.AlgorithmPracticeProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
@RequiredArgsConstructor
public class AlgorithmPracticeAbuseGuard {
    private final StringRedisTemplate redisTemplate;
    private final AlgorithmJudgeJobRepository jobRepository;
    private final AlgorithmPracticeProperties properties;

    public void validateRequest(String sourceCode, String customInput) {
        if (size(sourceCode) > properties.getMaxSourceBytes()) {
            throw new BadRequest("源代码大小超过限制");
        }
        if (size(customInput) > properties.getMaxCustomInputBytes()) {
            throw new BadRequest("自定义输入大小超过限制");
        }
    }

    public void checkAllowed(Long userId, boolean formal) {
        if (jobRepository.countActiveByUserIdAndScene(userId, AlgorithmJudgeScene.PRACTICE) >= properties
                .getMaxInflight()) {
            throw new DataConflict("当前有正在执行的练习任务，请等待完成后再试");
        }
        String action = formal ? "submit" : "run";
        long interval = formal ? properties.getSubmitIntervalMs() : properties.getRunIntervalMs();
        Boolean allowed = redisTemplate.opsForValue()
                .setIfAbsent(
                        "algorithm:practice:rate:" + userId + ":" + action,
                        "1",
                        Duration.ofMillis(interval));
        if (!Boolean.TRUE.equals(allowed)) {
            throw new TooManyRequests("练习操作过于频繁，请稍后再试");
        }
    }

    private int size(String value) {
        return value == null ? 0 : value.getBytes(StandardCharsets.UTF_8).length;
    }
}
