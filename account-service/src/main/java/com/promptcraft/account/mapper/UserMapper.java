package com.promptcraft.account.mapper;

import com.promptcraft.account.dto.auth.SignupRequest;
import com.promptcraft.account.dto.auth.UserProfileResponse;
import com.promptcraft.common.dto.UserDto;
import com.promptcraft.account.entity.User;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {

    User toEntity(SignupRequest signupRequest);

    UserProfileResponse toUserProfileResponse(User user);

    UserDto toUserDto(User user);

}
