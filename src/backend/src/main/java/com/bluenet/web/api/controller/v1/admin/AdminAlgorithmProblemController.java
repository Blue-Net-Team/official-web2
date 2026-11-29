package com.bluenet.web.api.controller.v1.admin;

import com.bluenet.web.api.converter.algorithm_problem.AlgorithmProblemConverter;
import com.bluenet.web.api.dto.algorithm_problem.AlgorithmProblemDTO;
import com.bluenet.web.api.dto.algorithm_problem.AlgorithmProblemScopeRequestDTO;
import com.bluenet.web.api.dto.algorithm_problem.AlgorithmProblemUsageDTO;
import com.bluenet.web.api.dto.algorithm_problem.CreateAlgorithmProblemRequestDTO;
import com.bluenet.web.api.dto.algorithm_problem.UpdateAlgorithmProblemRequestDTO;
import com.bluenet.web.application.service.AlgorithmProblemAppService;
import io.github.ivencn.infra.security.annotation.RequiresPermission;
import io.github.ivencn.infra.security.principal.AccessLevel;
import io.github.ivencn.infra.security.principal.UserCTX;
import io.github.ivencn.infra.web.response.PageDTO;
import io.github.ivencn.infra.web.response.ResponseMessage;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "算法题库管理")
@RestController
@RequestMapping("/api/v1/admin/algorithm-problems")
@RequiredArgsConstructor
public class AdminAlgorithmProblemController {
    private final AlgorithmProblemAppService problemAppService;
    private final AlgorithmProblemConverter converter;

    @GetMapping
    @RequiresPermission(name = "查询算法题库", value = "algorithm-problem:list", access = AccessLevel.PROTECTED)
    public ResponseMessage<PageDTO<AlgorithmProblemDTO>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String judgeStatus,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        return ResponseMessage.success(
                PageDTO.from(
                        problemAppService.listBank(keyword, judgeStatus, PageRequest.of(page, size))
                                .map(converter::toDTO)));
    }

    @GetMapping("/{id}")
    @RequiresPermission(name = "查询算法题详情", value = "algorithm-problem:read", access = AccessLevel.PROTECTED)
    public ResponseMessage<AlgorithmProblemDTO> get(@PathVariable Long id) {
        return ResponseMessage.success(converter.toDTO(problemAppService.get(id)));
    }

    @PostMapping
    @RequiresPermission(name = "创建算法题", value = "algorithm-problem:create", access = AccessLevel.PROTECTED)
    public ResponseMessage<AlgorithmProblemDTO> create(@Valid @RequestBody CreateAlgorithmProblemRequestDTO request) {
        return ResponseMessage.success(
                converter.toDTO(
                        problemAppService.create(UserCTX.getCurrentUserId(), converter.toCreateCommand(request))));
    }

    @PutMapping("/{id}")
    @RequiresPermission(name = "更新算法题", value = "algorithm-problem:update", access = AccessLevel.PROTECTED)
    public ResponseMessage<AlgorithmProblemDTO> update(
            @PathVariable Long id, @Valid @RequestBody UpdateAlgorithmProblemRequestDTO request) {
        return ResponseMessage
                .success(converter.toDTO(problemAppService.update(id, converter.toUpdateCommand(request))));
    }

    @PostMapping("/{id}/fork")
    @RequiresPermission(name = "派生算法题", value = "algorithm-problem:fork", access = AccessLevel.PROTECTED)
    public ResponseMessage<AlgorithmProblemDTO> fork(
            @PathVariable Long id, @Valid @RequestBody AlgorithmProblemScopeRequestDTO request) {
        return ResponseMessage.success(
                converter.toDTO(
                        problemAppService.fork(UserCTX.getCurrentUserId(), id, request.getScope())));
    }

    @PutMapping("/{id}/scope")
    @RequiresPermission(name = "变更算法题归属", value = "algorithm-problem:scope", access = AccessLevel.PROTECTED)
    public ResponseMessage<AlgorithmProblemDTO> changeScope(
            @PathVariable Long id, @Valid @RequestBody AlgorithmProblemScopeRequestDTO request) {
        return ResponseMessage.success(converter.toDTO(problemAppService.changeScope(id, request.getScope())));
    }

    @GetMapping("/{id}/usages")
    @RequiresPermission(name = "查询算法题引用", value = "algorithm-problem:usages", access = AccessLevel.PROTECTED)
    public ResponseMessage<List<AlgorithmProblemUsageDTO>> usages(@PathVariable Long id) {
        return ResponseMessage.success(problemAppService.listUsages(id).stream().map(converter::toDTO).toList());
    }

    @DeleteMapping("/{id}")
    @RequiresPermission(name = "删除算法题", value = "algorithm-problem:delete", access = AccessLevel.PROTECTED)
    public ResponseMessage<Void> delete(@PathVariable Long id) {
        problemAppService.delete(id);
        return ResponseMessage.success();
    }
}
