package com.bluenet.web.application.service.impl;

import com.bluenet.web.application.result.githuborg.GitHubOrgInvitationAdminResult;
import com.bluenet.web.domain.model.entity.Role;
import com.bluenet.web.domain.model.entity.User;
import com.bluenet.web.domain.model.enumerate.RoleType;
import com.bluenet.web.domain.model.vo.GitHubOrgInvitationResult;
import com.bluenet.web.domain.repository.RoleRepository;
import com.bluenet.web.domain.repository.UserRepository;
import com.bluenet.web.domain.service.GitHubOrgInvitationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("GitHubOrgInvitationAdminAppServiceImpl 单元测试")
@ExtendWith(MockitoExtension.class)
class GitHubOrgInvitationAdminAppServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private GitHubOrgInvitationService gitHubOrgInvitationService;

    private GitHubOrgInvitationAdminAppServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new GitHubOrgInvitationAdminAppServiceImpl(
                userRepository, roleRepository, gitHubOrgInvitationService);
    }

    private User user(Long id) {
        User user = User.reconstruct(id, "password");
        user.setRoleId(id);
        return user;
    }

    private void stubRole(User user, RoleType roleType) {
        when(roleRepository.findById(user.getRoleId()))
                .thenReturn(Optional.of(Role.reconstruct(user.getRoleId(), roleType.getName())));
    }

    @ParameterizedTest
    @EnumSource(value = RoleType.class, names = { "MEMBER", "DIRECTION_ADMIN", "SUPER_ADMIN" })
    @DisplayName("inviteUser: 成员及以上角色应返回领域服务的邀请结果")
    void inviteUser_memberOrAbove_shouldReturnResult(RoleType roleType) {
        User user = user(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        stubRole(user, roleType);
        when(gitHubOrgInvitationService.invite(user))
                .thenReturn(GitHubOrgInvitationResult.success("邀请已发送"));

        GitHubOrgInvitationAdminResult.Detail detail = service.inviteUser(1L);

        assertEquals(1L, detail.userId());
        assertTrue(detail.success());
        assertEquals("邀请已发送", detail.reason());
    }

    @Test
    @DisplayName("inviteUser: 考生应邀请失败且不调用 GitHub 服务")
    void inviteUser_candidate_shouldReject() {
        User user = user(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        stubRole(user, RoleType.CANDIDATE);

        GitHubOrgInvitationAdminResult.Detail detail = service.inviteUser(1L);

        assertFalse(detail.success());
        assertEquals("仅成员及以上角色可被邀请", detail.reason());
        verify(gitHubOrgInvitationService, never()).invite(user);
    }

    @Test
    @DisplayName("inviteUser: 无角色或未知角色应邀请失败")
    void inviteUser_missingOrUnknownRole_shouldReject() {
        User withoutRole = User.reconstruct(1L, "password");
        User withUnknownRole = user(2L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(withoutRole));
        when(userRepository.findById(2L)).thenReturn(Optional.of(withUnknownRole));
        when(roleRepository.findById(2L)).thenReturn(Optional.of(Role.reconstruct(2L, "UNKNOWN")));

        assertFalse(service.inviteUser(1L).success());
        assertFalse(service.inviteUser(2L).success());
        verify(gitHubOrgInvitationService, never()).invite(withoutRole);
        verify(gitHubOrgInvitationService, never()).invite(withUnknownRole);
    }

    @Test
    @DisplayName("inviteBatch: 混合结果应逐个处理并统计")
    void inviteBatch_mixedResults_shouldSummarize() {
        User user1 = user(1L);
        User user3 = user(3L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));
        when(userRepository.findById(2L)).thenReturn(Optional.empty());
        when(userRepository.findById(3L)).thenReturn(Optional.of(user3));
        stubRole(user1, RoleType.MEMBER);
        stubRole(user3, RoleType.DIRECTION_ADMIN);
        when(gitHubOrgInvitationService.invite(user1))
                .thenReturn(GitHubOrgInvitationResult.success("邀请已发送"));
        when(gitHubOrgInvitationService.invite(user3))
                .thenReturn(GitHubOrgInvitationResult.failure("未绑定 GitHub 且无邮箱，无法邀请"));

        GitHubOrgInvitationAdminResult.Batch batch = service.inviteBatch(List.of(1L, 2L, 3L));

        assertEquals(3, batch.total());
        assertEquals(1, batch.succeeded());
        assertEquals(2, batch.failed());
        assertEquals(3, batch.details().size());
        assertTrue(batch.details().get(0).success());
        assertFalse(batch.details().get(1).success());
        assertEquals("用户不存在", batch.details().get(1).reason());
        assertFalse(batch.details().get(2).success());
    }

    @Test
    @DisplayName("inviteBatch: 混合角色应仅邀请成员及以上并继续处理")
    void inviteBatch_mixedRoles_shouldOnlyInviteEligibleUsers() {
        User member = user(1L);
        User candidate = user(2L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(member));
        when(userRepository.findById(2L)).thenReturn(Optional.of(candidate));
        stubRole(member, RoleType.MEMBER);
        stubRole(candidate, RoleType.CANDIDATE);
        when(gitHubOrgInvitationService.invite(member))
                .thenReturn(GitHubOrgInvitationResult.success("邀请已发送"));

        GitHubOrgInvitationAdminResult.Batch batch = service.inviteBatch(List.of(1L, 2L));

        assertEquals(2, batch.total());
        assertEquals(1, batch.succeeded());
        assertEquals(1, batch.failed());
        assertFalse(batch.details().get(1).success());
        verify(gitHubOrgInvitationService, never()).invite(candidate);
    }
}
