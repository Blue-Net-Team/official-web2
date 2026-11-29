package com.bluenet.web.api.controller.v1.admin;

import com.bluenet.web.APIIntegrationTest;
import com.bluenet.web.application.result.algorithm_problem.AlgorithmProblemResult;
import com.bluenet.web.application.result.algorithm_problem.AlgorithmProblemUsageResult;
import com.bluenet.web.application.service.AlgorithmProblemAppService;
import com.bluenet.web.domain.model.entity.AlgorithmProblemTest;
import com.bluenet.web.domain.model.enumerate.AlgorithmProblemScope;
import com.bluenet.web.infrastructure.security.principal.WithSecurityPrincipal;
import com.bluenet.web.testconfig.TestSecurityConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestSecurityConfig.class)
class AdminAlgorithmProblemControllerIntegrationTest extends APIIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @MockitoBean
    private AlgorithmProblemAppService problemAppService;

    @Test
    @WithSecurityPrincipal(userId = 9999L, roleType = "SUPER_ADMIN", roleId = 1L, permissions = {
            "algorithm-problem:list" })
    void list_shouldReturnPageDTO() throws Exception {
        when(problemAppService.listBank(eq("sum"), eq("READY"), any()))
                .thenReturn(new PageImpl<>(List.of(result()), PageRequest.of(0, 10), 1));

        mockMvc.perform(
                get("/api/v1/admin/algorithm-problems")
                        .param("keyword", "sum")
                        .param("judgeStatus", "READY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(1))
                .andExpect(jsonPath("$.data.content[0].judgeStatus").value("READY"));
    }

    @Test
    @WithSecurityPrincipal(userId = 9999L, roleType = "SUPER_ADMIN", roleId = 1L, permissions = {
            "algorithm-problem:create" })
    void create_shouldUseCurrentUserAndReturnProblem() throws Exception {
        when(problemAppService.create(eq(9999L), any())).thenReturn(result());

        mockMvc.perform(
                post("/api/v1/admin/algorithm-problems")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                objectMapper.writeValueAsString(
                                        Map.of(
                                                "title",
                                                "A+B",
                                                "content",
                                                Map.of(
                                                        "type",
                                                        "algorithm",
                                                        "content",
                                                        "sum",
                                                        "starterCode",
                                                        Map.of("python", "print(1)")),
                                                "scope",
                                                "BANK"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("A+B"));
        verify(problemAppService).create(eq(9999L), any());
    }

    @Test
    @WithSecurityPrincipal(userId = 9999L, roleType = "SUPER_ADMIN", roleId = 1L, permissions = {
            "algorithm-problem:create" })
    void create_blankTitleShouldReturn400() throws Exception {
        mockMvc.perform(
                post("/api/v1/admin/algorithm-problems")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                objectMapper.writeValueAsString(
                                        Map.of("title", "", "content", Map.of("type", "algorithm")))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithSecurityPrincipal(userId = 9999L, roleType = "SUPER_ADMIN", roleId = 1L, permissions = {
            "algorithm-problem:fork", "algorithm-problem:scope", "algorithm-problem:usages",
            "algorithm-problem:delete" })
    void forkScopeUsagesAndDelete_shouldFollowConventions() throws Exception {
        when(problemAppService.fork(9999L, 1L, AlgorithmProblemScope.PRIVATE)).thenReturn(result());
        when(problemAppService.changeScope(1L, AlgorithmProblemScope.BANK)).thenReturn(result());
        when(problemAppService.listUsages(1L))
                .thenReturn(List.of(new AlgorithmProblemUsageResult(10L, 20L, 2, new BigDecimal("15"))));

        authenticate();
        mockMvc.perform(
                post("/api/v1/admin/algorithm-problems/1/fork")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scope\":\"PRIVATE\"}"))
                .andExpect(status().isOk());
        authenticate();
        mockMvc.perform(
                put("/api/v1/admin/algorithm-problems/1/scope")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scope\":\"BANK\"}"))
                .andExpect(status().isOk());
        authenticate();
        mockMvc.perform(get("/api/v1/admin/algorithm-problems/1/usages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].questionId").value(10));
        authenticate();
        mockMvc.perform(delete("/api/v1/admin/algorithm-problems/1"))
                .andExpect(status().isOk());
        verify(problemAppService).delete(1L);
    }

    @Test
    @WithSecurityPrincipal(roleType = "MEMBER", roleId = 3L, permissions = {})
    void list_withoutPermissionShouldReturn403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/algorithm-problems"))
                .andExpect(status().isForbidden());
    }

    private void authenticate() {
        io.github.ivencn.infra.security.principal.UserCTX.setPrincipal(
                new io.github.ivencn.infra.security.principal.SecurityPrincipal(
                        9999L,
                        com.bluenet.web.domain.model.enumerate.RoleType.SUPER_ADMIN,
                        java.util.Set.of(
                                "algorithm-problem:fork",
                                "algorithm-problem:scope",
                                "algorithm-problem:usages",
                                "algorithm-problem:delete")));
    }

    private AlgorithmProblemResult result() {
        return new AlgorithmProblemResult(
                1L, "A+B", AlgorithmProblemTest.validContent(), AlgorithmProblemScope.BANK,
                null, "READY", 2, 7L, null, null);
    }
}
