package com.developer.chatappbackend.user.mapper;

import com.developer.chatappbackend.user.dto.MeResponse;
import com.developer.chatappbackend.user.dto.UserResponse;
import com.developer.chatappbackend.user.entity.User;
import org.mapstruct.Mapper;

/**
 * MapStruct mapper for the straight 1:1 user projections. Join-heavy DTOs
 * (conversations, messages) are assembled in dedicated assemblers where computed
 * fields like attachment URLs require injected collaborators.
 */
@Mapper
public interface UserMapper {

    UserResponse toResponse(User user);

    MeResponse toMe(User user);
}
