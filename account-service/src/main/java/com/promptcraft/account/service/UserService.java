package com.promptcraft.account.service;

import com.promptcraft.account.dto.auth.UserProfileResponse;

public interface UserService {

    UserProfileResponse getProfile(Long userId);
}
