package com.promptcraft.account.service;

import com.promptcraft.account.dto.auth.AuthResponse;
import com.promptcraft.account.dto.auth.LoginRequest;
import com.promptcraft.account.dto.auth.SignupRequest;
import org.jspecify.annotations.Nullable;

public interface AuthService {
    AuthResponse signup(SignupRequest request);

    AuthResponse login(LoginRequest request);
}
