package com.promptcraft.account.controller;

import com.promptcraft.account.dto.auth.AuthResponse;
import com.promptcraft.account.dto.auth.LoginRequest;
import com.promptcraft.account.dto.auth.SignupRequest;
import com.promptcraft.account.dto.auth.UserProfileResponse;
import com.promptcraft.account.service.AuthService;
import com.promptcraft.account.service.UserService;
import com.promptcraft.common.security.AuthUtil;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class AuthController {

    private final AuthService authService;
    private final UserService userService;
    private final AuthUtil authUtil;

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(@Valid @RequestBody SignupRequest request){
        return ResponseEntity.ok(authService.signup(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request){
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getProfile(){
        Long userId = authUtil.getCurrentUserId();
        return ResponseEntity.ok(userService.getProfile(userId));
    }

}
