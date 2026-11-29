package com.promptcraft.workspace.service;

import com.promptcraft.workspace.dto.member.InviteMemberRequest;
import com.promptcraft.workspace.dto.member.MemberResponse;
import com.promptcraft.workspace.dto.member.UpdateMemberRoleRequest;

import java.util.List;

public interface ProjectMemberService {

    List<MemberResponse> getProjectMembers(Long projectId);

    MemberResponse inviteMember(Long projectId, InviteMemberRequest request);

    MemberResponse updateMemberRole(Long projectId, Long memberId, UpdateMemberRoleRequest request);

    void removeMember(Long projectId, Long memberId);
}
