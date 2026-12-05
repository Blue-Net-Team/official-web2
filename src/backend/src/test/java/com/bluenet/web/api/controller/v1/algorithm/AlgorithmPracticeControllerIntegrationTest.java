package com.bluenet.web.api.controller.v1.algorithm;

import com.bluenet.web.APIIntegrationTest;
import com.bluenet.web.application.result.algorithm_practice.AlgorithmPracticeResult;
import com.bluenet.web.application.service.AlgorithmPracticeAppService;
import com.bluenet.web.domain.exception.Forbidden;
import com.bluenet.web.domain.model.entity.AlgorithmProblemTest;
import com.bluenet.web.domain.model.enumerate.AlgorithmTestcaseType;
import com.bluenet.web.domain.model.enumerate.JudgeJobStatus;
import com.bluenet.web.domain.model.enumerate.PracticeProgressStatus;
import com.bluenet.web.domain.model.enumerate.ProgrammingLanguage;
import com.bluenet.web.infrastructure.security.principal.WithSecurityPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AlgorithmPracticeControllerIntegrationTest extends APIIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private AlgorithmPracticeAppService service;

    @Test
    void anonymousShouldReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/algorithm-practice/problems"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithSecurityPrincipal(userId = 7L, roleType = "CANDIDATE", roleId = 4L)
    void listAndDetailShouldUseAuthenticatedConventions() throws Exception {
        when(service.listProblems(eq("sum"), eq(ProgrammingLanguage.PYTHON), any()))
                .thenReturn(
                        new PageImpl<>(List.of(
                                new AlgorithmPracticeResult.ProblemListItem(
                                        1L, "A+B", List.of("python"), PracticeProgressStatus.ACCEPTED,
                                        null, 3L, null, null)),
                                PageRequest.of(0, 10), 1));
        when(service.getProblem(1L)).thenReturn(
                new AlgorithmPracticeResult.ProblemDetail(
                        1L, "A+B", AlgorithmProblemTest.validContent(), List.of(
                                new AlgorithmPracticeResult.LanguageLimit("python", 1000, 1024, 100))));

        authenticate();
        mockMvc.perform(
                get("/api/v1/algorithm-practice/problems")
                        .param("keyword", "sum")
                        .param("language", "python"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].progress").value("ACCEPTED"));
        authenticate();
        mockMvc.perform(get("/api/v1/algorithm-practice/problems/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.languageLimits[0].timeLimitMs").value(1000));
    }

    @Test
    @WithSecurityPrincipal(userId = 7L, roleType = "CANDIDATE", roleId = 4L)
    void runSubmitHistoryAndPollShouldReturnIndependentPracticeFields() throws Exception {
        AlgorithmPracticeResult.SubmitResult run = new AlgorithmPracticeResult.SubmitResult(
                null, 10L, AlgorithmTestcaseType.DEFAULT_RUN, JudgeJobStatus.PENDING);
        AlgorithmPracticeResult.SubmitResult submit = new AlgorithmPracticeResult.SubmitResult(
                20L, 11L, AlgorithmTestcaseType.FORMAL, JudgeJobStatus.PENDING);
        AlgorithmPracticeResult.SubmissionSummary summary = new AlgorithmPracticeResult.SubmissionSummary(
                20L, 1L, ProgrammingLanguage.PYTHON, JudgeJobStatus.PENDING, null,
                0, 0, null, null, "等待判题", null, null);
        when(service.run(any())).thenReturn(run);
        when(service.submit(any())).thenReturn(submit);
        when(service.listSubmissions(eq(1L), any()))
                .thenReturn(new PageImpl<>(List.of(summary), PageRequest.of(0, 10), 1));
        when(service.getSubmission(20L)).thenReturn(
                new AlgorithmPracticeResult.SubmissionDetail(
                        summary, "print(1)", List.of()));
        when(service.getJob(11L)).thenReturn(
                new AlgorithmPracticeResult.PollResult(
                        11L, AlgorithmTestcaseType.FORMAL, JudgeJobStatus.PENDING, "等待判题", List.of(), summary));

        authenticate();
        mockMvc.perform(
                post("/api/v1/algorithm-practice/problems/1/run").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"python\",\"sourceCode\":\"print(1)\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.submissionId").doesNotExist());
        authenticate();
        mockMvc.perform(
                post("/api/v1/algorithm-practice/problems/1/submissions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"python\",\"sourceCode\":\"print(1)\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.submissionId").value(20));
        authenticate();
        mockMvc.perform(get("/api/v1/algorithm-practice/problems/1/submissions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(20));
        authenticate();
        mockMvc.perform(get("/api/v1/algorithm-practice/submissions/20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sourceCode").value("print(1)"));
        authenticate();
        mockMvc.perform(get("/api/v1/algorithm-practice/jobs/11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.submission.id").value(20));
    }

    @Test
    @WithSecurityPrincipal(userId = 7L, roleType = "CANDIDATE", roleId = 4L)
    void invalidAndForeignRequestsShouldReturn400Or403() throws Exception {
        authenticate();
        mockMvc.perform(
                post("/api/v1/algorithm-practice/problems/1/submissions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"python\",\"sourceCode\":\" \"}"))
                .andExpect(status().isBadRequest());
        when(service.getSubmission(99L)).thenThrow(new Forbidden("无权查看该练习提交"));
        authenticate();
        mockMvc.perform(get("/api/v1/algorithm-practice/submissions/99"))
                .andExpect(status().isForbidden());
    }

    private void authenticate() {
        io.github.ivencn.infra.security.principal.UserCTX.setPrincipal(
                new io.github.ivencn.infra.security.principal.SecurityPrincipal(
                        7L, com.bluenet.web.domain.model.enumerate.RoleType.CANDIDATE, java.util.Set.of()));
    }
}
