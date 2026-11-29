package com.bluenet.web.api.controller.v1.admin;

import com.bluenet.web.api.converter.judge.JudgeProblemConfigRequestConverter;
import com.bluenet.web.api.converter.judge.JudgeProblemConfigResponseConverter;
import com.bluenet.web.api.dto.judge.ConfirmJudgeLanguageLimitRequestDTO;
import com.bluenet.web.api.dto.judge.JudgeProblemConfigDTO;
import com.bluenet.web.api.dto.judge.UpsertJudgeProblemConfigRequestDTO;
import com.bluenet.web.application.service.JudgeProblemConfigAdminService;
import io.github.ivencn.infra.security.annotation.RequiresPermission;
import io.github.ivencn.infra.security.principal.AccessLevel;
import io.github.ivencn.infra.web.response.ResponseMessage;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "算法题库判题配置")
@RestController
@RequestMapping("/api/v1/admin/judge/problems/{problemId}/config")
@RequiredArgsConstructor
public class AdminJudgeProblemDefinitionConfigController {
    private final JudgeProblemConfigAdminService configService;
    private final JudgeProblemConfigRequestConverter requestConverter;
    private final JudgeProblemConfigResponseConverter responseConverter;

    @PutMapping
    @RequiresPermission(name = "保存题库判题配置", value = "algorithm-problem:judge-config-upsert", access = AccessLevel.PROTECTED)
    public ResponseMessage<JudgeProblemConfigDTO> upsert(
            @PathVariable Long problemId, @Valid @RequestBody UpsertJudgeProblemConfigRequestDTO request) {
        return ResponseMessage.success(
                responseConverter.toDTO(
                        configService.upsert(problemId, requestConverter.toUpsertCommand(request))));
    }

    @GetMapping
    @RequiresPermission(name = "查询题库判题配置", value = "algorithm-problem:judge-config-read", access = AccessLevel.PROTECTED)
    public ResponseMessage<JudgeProblemConfigDTO> get(@PathVariable Long problemId) {
        return configService.findByProblemId(problemId)
                .map(responseConverter::toDTO)
                .map(ResponseMessage::success)
                .orElseGet(() -> ResponseMessage.error(404, "判题配置不存在"));
    }

    @PostMapping("/generation-tasks")
    @RequiresPermission(name = "生成题库测试数据", value = "algorithm-problem:judge-generate", access = AccessLevel.PROTECTED)
    public ResponseMessage<Void> generate(@PathVariable Long problemId) {
        configService.requestGeneration(problemId);
        return ResponseMessage.success();
    }

    @PutMapping("/language-limits/{language}")
    @RequiresPermission(name = "确认题库语言限制", value = "algorithm-problem:judge-limit", access = AccessLevel.PROTECTED)
    public ResponseMessage<Void> confirmLimit(
            @PathVariable Long problemId,
            @PathVariable String language,
            @Valid @RequestBody ConfirmJudgeLanguageLimitRequestDTO request) {
        configService
                .confirmLanguageLimit(problemId, language, requestConverter.toConfirmLanguageLimitCommand(request));
        return ResponseMessage.success();
    }
}
