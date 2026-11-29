package com.bluenet.web.api.controller.v1.admin;

import io.github.ivencn.infra.web.response.PageDTO;
import io.github.ivencn.infra.web.response.ResponseMessage;
import com.bluenet.web.api.dto.assessment_question.AssessmentQuestionDTO;
import com.bluenet.web.api.dto.assessment_question.CloneQuestionRequestDTO;
import com.bluenet.web.api.dto.assessment_question.CreateQuestionRequestDTO;
import com.bluenet.web.api.dto.assessment_question.ResponseMessageAssessmentQuestion;
import com.bluenet.web.api.dto.assessment_question.ResponseMessageAssessmentQuestionList;
import com.bluenet.web.api.dto.assessment_question.UpdateQuestionRequestDTO;
import com.bluenet.web.application.command.assessment_question.AssessmentQuestionCommands;
import com.bluenet.web.api.converter.assessment_question.AssessmentQuestionRequestConverter;
import com.bluenet.web.api.converter.assessment_question.AssessmentQuestionResponseConverter;
import com.bluenet.web.application.service.AssessmentQuestionAppService;
import com.bluenet.web.domain.model.enumerate.QuestionType;
import io.github.ivencn.infra.security.principal.AccessLevel;
import io.github.ivencn.infra.security.principal.UserCTX;
import io.github.ivencn.infra.security.annotation.RequiresPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 考题管理控制器
 * <p>
 * 提供考题管理接口，需要管理员权限
 * </p>
 */
@Tag(name = "考题管理", description = "考题管理接口，需要管理员权限")
@RestController
@RequestMapping("/api/v1/admin/assessment-questions")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearer-jwt")
public class AdminAssessmentQuestionController {
    private final AssessmentQuestionAppService assessmentQuestionAppService;
    private final AssessmentQuestionRequestConverter assessmentQuestionRequestConverter;
    private final AssessmentQuestionResponseConverter responseConverter;

    @Operation(summary = "创建考题", description = "创建新的考题")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "创建成功", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessageAssessmentQuestion.class))),
            @ApiResponse(responseCode = "400", description = "参数错误", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessage.class))),
            @ApiResponse(responseCode = "409", description = "题号重复", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessage.class)))
    })
    @RequiresPermission(name = "创建考题", value = "assessment-question:create", access = AccessLevel.PROTECTED)
    @PostMapping
    public ResponseMessage<AssessmentQuestionDTO> createQuestion(
            @Valid @RequestBody CreateQuestionRequestDTO request) {
        AssessmentQuestionCommands.CreateAssessmentQuestionCommand command = assessmentQuestionRequestConverter
                .toCommand(request);
        AssessmentQuestionDTO created = responseConverter
                .toDTO(
                        command.questionType() == QuestionType.ALGORITHM
                                ? assessmentQuestionAppService
                                        .createAlgorithmQuestion(UserCTX.getCurrentUserId(), command)
                                : assessmentQuestionAppService.createQuestion(command));
        return ResponseMessage.success(created);
    }

    @Operation(summary = "克隆考题", description = "将单道考题独立克隆到同方向的目标考核时间；算法题复制判题源码配置并重置为草稿")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "克隆成功", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessageAssessmentQuestion.class))),
            @ApiResponse(responseCode = "400", description = "参数错误或源目标考核时间相同", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessage.class))),
            @ApiResponse(responseCode = "403", description = "无克隆权限或方向越权", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessage.class))),
            @ApiResponse(responseCode = "404", description = "源考题或目标考核时间不存在", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessage.class))),
            @ApiResponse(responseCode = "409", description = "目标题号重复", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessage.class)))
    })
    @RequiresPermission(name = "克隆考题", value = "assessment-question:clone", access = AccessLevel.PROTECTED)
    @PostMapping("/{id}/clone")
    public ResponseMessage<AssessmentQuestionDTO> cloneQuestion(
            @Parameter(description = "源考题ID", required = true) @PathVariable Long id,
            @Valid @RequestBody CloneQuestionRequestDTO request) {
        Long userId = UserCTX.getCurrentUserId();
        AssessmentQuestionCommands.CloneAssessmentQuestionCommand command = assessmentQuestionRequestConverter
                .toCommand(id, request);
        AssessmentQuestionDTO cloned = responseConverter
                .toDTO(assessmentQuestionAppService.cloneQuestion(userId, command));
        return ResponseMessage.success(cloned);
    }

    @Operation(summary = "更新考题", description = "更新考题信息")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "更新成功", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessageAssessmentQuestion.class))),
            @ApiResponse(responseCode = "400", description = "参数错误", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessage.class))),
            @ApiResponse(responseCode = "404", description = "考题不存在", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessage.class)))
    })
    @RequiresPermission(name = "更新考题", value = "assessment-question:update", access = AccessLevel.PROTECTED)
    @PutMapping("/{id}")
    public ResponseMessage<AssessmentQuestionDTO> updateQuestion(
            @Parameter(description = "考题ID", required = true) @PathVariable Long id,
            @Valid @RequestBody UpdateQuestionRequestDTO request) {
        AssessmentQuestionCommands.UpdateAssessmentQuestionCommand command = assessmentQuestionRequestConverter
                .toCommand(id, request);
        AssessmentQuestionDTO updated = responseConverter
                .toDTO(assessmentQuestionAppService.updateQuestion(command));
        return ResponseMessage.success(updated);
    }

    @Operation(summary = "删除考题", description = "删除考题")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "删除成功", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessage.class))),
            @ApiResponse(responseCode = "404", description = "考题不存在", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessage.class)))
    })
    @RequiresPermission(name = "删除考题", value = "assessment-question:delete", access = AccessLevel.PROTECTED)
    @DeleteMapping("/{id}")
    public ResponseMessage<Void> deleteQuestion(
            @Parameter(description = "考题ID", required = true) @PathVariable Long id) {
        assessmentQuestionAppService.deleteQuestion(id);
        return ResponseMessage.success(null);
    }

    @Operation(summary = "分页查询考题列表", description = "管理端分页查询指定考核时间下的考题列表")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "查询成功", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ResponseMessageAssessmentQuestionList.class)))
    })
    @RequiresPermission(name = "查询考题列表", value = "assessment-question:list", access = AccessLevel.PROTECTED)
    @GetMapping
    public ResponseMessage<PageDTO<AssessmentQuestionDTO>> listQuestions(
            @Parameter(description = "考核时间ID", required = true) @RequestParam Long assessmentTimeId,
            @Parameter(description = "页码（从0开始，默认0）") @RequestParam(required = false, defaultValue = "0") Integer page,
            @Parameter(description = "每页大小（默认10）") @RequestParam(required = false, defaultValue = "10") Integer size) {
        PageDTO<AssessmentQuestionDTO> result = PageDTO.from(
                assessmentQuestionAppService.listQuestionsForAdmin(assessmentTimeId, page, size)
                        .map(responseConverter::toDTO));
        return ResponseMessage.success(result);
    }

    @Operation(summary = "更新题目附件", description = "通过已上传的 fileId 更新指定题目的附件，文件类型必须为 ASSESSMENT_ATTACHMENT")
    @SecurityRequirement(name = "cookie-auth")
    @RequiresPermission(name = "更新题目附件", value = "assessment-question:update-attachment", access = AccessLevel.PROTECTED)
    @PutMapping("/{id}/attachment")
    public ResponseMessage<Void> updateAttachment(
            @Parameter(description = "考题ID", required = true) @PathVariable Long id,
            @Parameter(description = "文件ID", required = true) @RequestParam("fileId") Long fileId) {
        assessmentQuestionAppService.updateAttachment(id, fileId);
        return ResponseMessage.success();
    }
}
