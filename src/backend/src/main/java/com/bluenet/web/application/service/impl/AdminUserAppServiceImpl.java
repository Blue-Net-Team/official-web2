package com.bluenet.web.application.service.impl;

import com.bluenet.web.application.result.adminuser.AdminUserResult;
import com.bluenet.web.application.command.adminuser.AdminUserCommands;
import com.bluenet.web.application.query.adminuser.GetUserListQuery;
import com.bluenet.web.application.service.AdminUserAppService;
import com.bluenet.web.domain.exception.BadRequest;
import com.bluenet.web.domain.exception.DataNotFound;
import com.bluenet.web.domain.model.entity.College;
import com.bluenet.web.domain.model.entity.User;
import com.bluenet.web.domain.model.enumerate.Gender;
import com.bluenet.web.domain.model.enumerate.RoleType;
import com.bluenet.web.domain.model.entity.Role;
import com.bluenet.web.domain.repository.CollegeRepository;
import com.bluenet.web.domain.repository.RoleRepository;
import com.bluenet.web.domain.repository.UserRepository;
import com.bluenet.web.domain.service.ReferralCodeGenerator;
import com.bluenet.web.infrastructure.config.properties.SystemUserProperties;
import io.github.ivencn.infra.security.principal.UserCTX;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class AdminUserAppServiceImpl implements AdminUserAppService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CollegeRepository collegeRepository;
    private final PasswordEncoder passwordEncoder;
    private final ReferralCodeGenerator referralCodeGenerator;
    private final SystemUserProperties systemUserProperties;

    private static final int MAX_BATCH_SIZE = 50;

    @Override
    public Page<AdminUserResult.ListItem> getUserList(GetUserListQuery query) {
        Pageable pageable = PageRequest.of(
                query.page() != null ? query.page() : 0,
                query.size() != null ? query.size() : 20);
        Page<User> userPage = userRepository.findPage(
                pageable,
                query.roleId(),
                query.direction(),
                query.collegeId(),
                query.keyword(),
                query.minimumRole());
        return userPage.map(this::toListItem);
    }

    @Override
    public AdminUserResult.Detail getUserDetail(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new DataNotFound("用户不存在"));
        UserRepository.UserStatistics stats = userRepository.getStatistics(userId);
        return toDetail(user, stats);
    }

    @Override
    @Transactional
    public void updateUser(AdminUserCommands.UpdateUserCommand command) {
        User user = userRepository.findById(command.userId())
                .orElseThrow(() -> new DataNotFound("用户不存在"));
        user.updateAdminFields(
                command.roleId(),
                command.direction(),
                command.disable(),
                command.job(),
                command.studentId(),
                command.email(),
                command.username(),
                command.nickname(),
                command.collegeId(),
                command.major(),
                command.gender(),
                command.assessmentGradeYear());
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void resetPassword(AdminUserCommands.ResetPasswordCommand command) {
        User user = userRepository.findById(command.userId())
                .orElseThrow(() -> new DataNotFound("用户不存在"));
        if (!command.newPassword().equals(command.confirmPassword())) {
            throw new IllegalArgumentException("两次输入的密码不一致");
        }
        String encodedPassword = passwordEncoder.encode(command.newPassword());
        user.changePassword(encodedPassword);
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void deleteUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new DataNotFound("用户不存在"));
        preventProtectedUserDeletion(user);
        userRepository.deleteByIdWithCascade(userId);
    }

    @Override
    @Transactional
    public void batchDelete(AdminUserCommands.BatchOperateCommand command) {
        validateBatchSize(command.userIds());
        for (Long userId : command.userIds()) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                preventProtectedUserDeletion(user);
                userRepository.deleteByIdWithCascade(userId);
            }
        }
    }

    @Override
    @Transactional
    public void batchDisable(AdminUserCommands.BatchOperateCommand command, Boolean disable) {
        validateBatchSize(command.userIds());
        List<User> usersToUpdate = new java.util.ArrayList<>();
        for (Long userId : command.userIds()) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                preventSuperAdminModification(user);
                user.setDisable(disable);
                usersToUpdate.add(user);
            }
        }
        if (!usersToUpdate.isEmpty()) {
            userRepository.saveAll(usersToUpdate);
        }
    }

    @Override
    @Transactional
    public void batchUpdateRole(AdminUserCommands.BatchUpdateRoleCommand command) {
        validateBatchSize(command.userIds());
        List<User> usersToUpdate = new java.util.ArrayList<>();
        for (Long userId : command.userIds()) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                user.setRoleId(command.roleId());
                usersToUpdate.add(user);
            }
        }
        if (!usersToUpdate.isEmpty()) {
            userRepository.saveAll(usersToUpdate);
        }
    }

    @Override
    @Transactional
    public AdminUserResult.Created createUser(AdminUserCommands.CreateUserCommand command) {
        // 校验学号唯一性
        if (userRepository.findByStudentId(command.studentId()).isPresent()) {
            throw new BadRequest("学号已存在: " + command.studentId());
        }

        // 校验角色存在性
        Role role = roleRepository.findById(command.roleId()).orElse(null);
        if (role == null) {
            throw new BadRequest("角色不存在");
        }

        // 不允许直接创建 SUPER_ADMIN
        if (RoleType.SUPER_ADMIN.getName().equals(role.getName())) {
            throw new BadRequest("不允许通过此接口创建超级管理员");
        }

        // 前端已进行 SHA256 哈希，后端直接做 BCrypt 加密
        String encodedPassword = passwordEncoder.encode(command.password());

        // 生成内推码
        String referralCode = referralCodeGenerator.generate();

        // 构造用户实体
        User user = User.create(
                command.studentId(),
                command.email(),
                command.roleId(),
                encodedPassword,
                command.username(),
                command.nickname(),
                command.collegeId(),
                command.major(),
                command.assessmentGradeYear(),
                command.direction(),
                command.gender() != null ? command.gender() : Gender.UNKNOWN,
                command.job(),
                null,
                null,
                null,
                null,
                referralCode,
                null);

        userRepository.save(user);

        return new AdminUserResult.Created(user.getId(), user.getStudentId(), user.getUsername(), user.getRoleId());
    }

    private void validateBatchSize(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            throw new BadRequest("用户ID列表不能为空");
        }
        if (userIds.size() > MAX_BATCH_SIZE) {
            throw new BadRequest("批量操作最多支持 " + MAX_BATCH_SIZE + " 个用户");
        }
    }

    private void preventSuperAdminModification(User user) {
        Role role = roleRepository.findById(user.getRoleId()).orElse(null);
        if (role != null && RoleType.SUPER_ADMIN.getName().equals(role.getName())) {
            throw new BadRequest("不能对超级管理员执行此操作");
        }
    }

    private void preventProtectedUserDeletion(User user) {
        preventSuperAdminModification(user);
        if (systemUserProperties.getStudentId().equals(user.getStudentId())) {
            throw new BadRequest("不能删除系统账号");
        }
        Long currentUserId = UserCTX.getCurrentUserId();
        if (currentUserId != null && currentUserId.equals(user.getId())) {
            throw new BadRequest("不能删除自己的账号");
        }
    }

    private AdminUserResult.ListItem toListItem(User user) {
        String roleName = null;
        if (user.getRoleId() != null) {
            Role role = roleRepository.findById(user.getRoleId()).orElse(null);
            roleName = role != null ? role.getName() : null;
        }
        String collegeName = null;
        if (user.getCollegeId() != null) {
            collegeName = collegeRepository.findById(user.getCollegeId())
                    .map(College::getName)
                    .orElse(null);
        }
        return new AdminUserResult.ListItem(
                user.getId(), user.getStudentId(), user.getUsername(), user.getNickname(),
                user.getEmail(), user.getRoleId(), roleName, user.getDirection(),
                user.getCollegeId(), collegeName, user.getMajor(), user.getGender(), user.getJob(),
                user.getDisable(), user.getAvatarId(), user.getAssessmentGradeYear(),
                user.getGithubUsername());
    }

    private AdminUserResult.Detail toDetail(User user, UserRepository.UserStatistics stats) {
        String roleName = null;
        if (user.getRoleId() != null) {
            Role role = roleRepository.findById(user.getRoleId()).orElse(null);
            roleName = role != null ? role.getName() : null;
        }
        String collegeName = null;
        if (user.getCollegeId() != null) {
            collegeName = collegeRepository.findById(user.getCollegeId())
                    .map(College::getName)
                    .orElse(null);
        }
        return new AdminUserResult.Detail(
                user.getId(), user.getStudentId(), user.getUsername(), user.getNickname(),
                user.getEmail(), user.getRoleId(), roleName, user.getDirection(),
                user.getCollegeId(), collegeName, user.getMajor(), user.getGender(), user.getJob(),
                user.getDisable(), user.getAvatarId(), user.getGithubUsername(),
                user.getBio(), user.getAssessmentGradeYear(),
                stats.experienceCount(), stats.achievementCount(),
                stats.answerCount(), stats.commentCount());
    }
}
