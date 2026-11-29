package com.bluenet.web.infrastructure.storage;

import com.bluenet.web.DBIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class JudgeAssetStorageIntegrationTest extends DBIntegrationTest {
    @Autowired
    private JudgeAssetStorage judgeAssetStorage;

    @Test
    void storage_shouldReadLegacyKeysAndIsolateProblemNamespaces() {
        String problemKey = "problems/101/current/generator/main.py";
        String legacyKey = "questions/55/current/testcases/0001-legacy.in";
        String otherKey = "problems/202/current/generator/main.py";
        judgeAssetStorage.put(problemKey, "print(1)".getBytes(StandardCharsets.UTF_8), "text/plain");
        judgeAssetStorage.put(legacyKey, "1 2".getBytes(StandardCharsets.UTF_8), "text/plain");
        judgeAssetStorage.put(otherKey, "print(2)".getBytes(StandardCharsets.UTF_8), "text/plain");

        assertThat(judgeAssetStorage.get(problemKey)).containsExactly("print(1)".getBytes(StandardCharsets.UTF_8));
        assertThat(judgeAssetStorage.get(legacyKey)).containsExactly("1 2".getBytes(StandardCharsets.UTF_8));

        judgeAssetStorage.delete(legacyKey);
        assertThat(judgeAssetStorage.get(legacyKey)).isEmpty();
        assertThat(judgeAssetStorage.get(problemKey)).isNotEmpty();

        judgeAssetStorage.deleteByPrefix("problems/101/current/");
        assertThat(judgeAssetStorage.get(problemKey)).isEmpty();
        assertThat(judgeAssetStorage.get(otherKey)).containsExactly("print(2)".getBytes(StandardCharsets.UTF_8));
    }
}
