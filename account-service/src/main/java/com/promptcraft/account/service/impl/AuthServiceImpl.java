package com.promptcraft.account.service.impl;

import com.promptcraft.common.error.exceptions.BadRequestException;
import com.promptcraft.account.dto.auth.AuthResponse;
import com.promptcraft.account.dto.auth.LoginRequest;
import com.promptcraft.account.dto.auth.SignupRequest;
import com.promptcraft.account.entity.User;
import com.promptcraft.account.mapper.UserMapper;
import com.promptcraft.account.repository.UserRepository;
import com.promptcraft.common.security.AuthUtil;
import com.promptcraft.common.security.JwtUserPrincipal;
import com.promptcraft.account.service.AuthService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class AuthServiceImpl implements AuthService {

    UserRepository userRepository;
    UserMapper userMapper;
    PasswordEncoder passwordEncoder;
    AuthUtil authUtil;
    AuthenticationManager authenticationManager;

    @Override
    public AuthResponse signup(SignupRequest request) {
        userRepository.findByUsername(request.username()).ifPresent(
                user -> {
                    throw new BadRequestException("A user with the username" + request.username() +" already exists");
                }
        );

        User user = userMapper.toEntity(request);
        user.setPassword(passwordEncoder.encode(request.password()));
        userRepository.save(user);

        JwtUserPrincipal jwtPrincipal = new JwtUserPrincipal(
                user.getId(), user.getUsername(), new ArrayList<>());
        String token = authUtil.generateAccessToken(jwtPrincipal);
        return new AuthResponse(token, userMapper.toUserProfileResponse(user));
    }

    @Override
    public AuthResponse login(LoginRequest request) {

//        User user = userRepository.findByUsername(request.username()).orElseThrow(
//                 throw new BadRequestException("No user with username " + request.username() + "exists in the database");
//        );
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password())
        );

//        User user = (User) authentication.getPrincipal();
        UserDetails principal = (UserDetails) authentication.getPrincipal();
        User user = userRepository.findByUsername(principal.getUsername())
                .orElseThrow(() -> new BadRequestException("No user with username " + principal.getUsername() + " exists in the database"));

        JwtUserPrincipal jwtPrincipal = new JwtUserPrincipal(
                user.getId(), user.getUsername(), new ArrayList<>());
        String token = authUtil.generateAccessToken(jwtPrincipal);
        return new AuthResponse(token, userMapper.toUserProfileResponse(user));
    }
}
