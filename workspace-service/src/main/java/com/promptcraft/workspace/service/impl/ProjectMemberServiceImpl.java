package com.promptcraft.workspace.service.impl;

import com.promptcraft.common.dto.UserDto;
import com.promptcraft.common.error.exceptions.BadRequestException;
import com.promptcraft.common.error.exceptions.ResourceNotFoundException;
import com.promptcraft.common.security.AuthUtil;
import com.promptcraft.workspace.client.AccountClient;
import com.promptcraft.workspace.dto.member.InviteMemberRequest;
import com.promptcraft.workspace.dto.member.MemberResponse;
import com.promptcraft.workspace.dto.member.UpdateMemberRoleRequest;
import com.promptcraft.workspace.entity.Project;
import com.promptcraft.workspace.entity.ProjectMember;
import com.promptcraft.workspace.entity.ProjectMemberId;
import com.promptcraft.workspace.repository.ProjectMemberRepository;
import com.promptcraft.workspace.repository.ProjectRepository;
import com.promptcraft.workspace.service.ProjectMemberService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
@RequiredArgsConstructor
@Transactional
public class ProjectMemberServiceImpl implements ProjectMemberService {

    ProjectMemberRepository projectMemberRepository;
    ProjectRepository projectRepository;
    AuthUtil authUtil;
    AccountClient accountClient;

    @Override
    @PreAuthorize("@security.canViewMembers(#projectId)")
    public List<MemberResponse> getProjectMembers(Long projectId) {
        return projectMemberRepository.findByIdProjectId(projectId)
                .stream()
                .map(this::toMemberResponse)
                .toList();
    }

    @Override
    @PreAuthorize("@security.canManageMembers(#projectId)")
    public MemberResponse inviteMember(Long projectId, InviteMemberRequest request) {

        Long currentUserId = authUtil.getCurrentUserId();
        Project project = getAccessibleProject(projectId, currentUserId);

        UserDto invitee = accountClient.getUserByUsername(request.username())
                .orElseThrow(() -> new ResourceNotFoundException("User", request.username()));

        if (invitee.id().equals(currentUserId)) {
            throw new BadRequestException("You are already a member of this project");
        }

        ProjectMemberId memberId = new ProjectMemberId(projectId, invitee.id());

        if (projectMemberRepository.existsById(memberId)) {
            throw new BadRequestException("User is already a member of this project");
        }

        ProjectMember member = ProjectMember.builder()
                .id(memberId)
                .project(project)
                .projectRole(request.role())
                .invitedAt(Instant.now())
                .build();

        projectMemberRepository.save(member);

        return new MemberResponse(invitee.id(), invitee.username(), invitee.name(),
                member.getProjectRole(), member.getInvitedAt());
    }

    @Override
    @PreAuthorize("@security.canManageMembers(#projectId)")
    public MemberResponse updateMemberRole(Long projectId, Long memberId, UpdateMemberRoleRequest request) {

        Long currentUserId = authUtil.getCurrentUserId();
        getAccessibleProject(projectId, currentUserId);

        ProjectMember member = projectMemberRepository.findById(new ProjectMemberId(projectId, memberId))
                .orElseThrow(() -> new ResourceNotFoundException("Member", memberId.toString()));

        member.setProjectRole(request.role());
        projectMemberRepository.save(member);

        return toMemberResponse(member);
    }

    @Override
    @PreAuthorize("@security.canManageMembers(#projectId)")
    public void removeMember(Long projectId, Long memberId) {

        Long currentUserId = authUtil.getCurrentUserId();
        getAccessibleProject(projectId, currentUserId);

        ProjectMemberId id = new ProjectMemberId(projectId, memberId);
        if (!projectMemberRepository.existsById(id)) {
            throw new ResourceNotFoundException("Member", memberId.toString());
        }

        projectMemberRepository.deleteById(id);
    }

    private MemberResponse toMemberResponse(ProjectMember member) {
        Long userId = member.getId().getUserId();
        UserDto user = accountClient.getUserById(userId).orElse(null);

        return new MemberResponse(
                userId,
                user != null ? user.username() : null,
                user != null ? user.name() : null,
                member.getProjectRole(),
                member.getInvitedAt()
        );
    }

    private Project getAccessibleProject(Long projectId, Long userId) {
        return projectRepository.findAccessibleProjectById(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));
    }
}
