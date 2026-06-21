package com.developer.chatappbackend.user;

import com.developer.chatappbackend.exception.Exceptions.BadRequestException;
import com.developer.chatappbackend.user.dto.UserResponse;
import com.developer.chatappbackend.user.entity.UserBlock;
import com.developer.chatappbackend.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BlockService {

    private final UserBlockRepository blockRepository;
    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Transactional
    public void block(UUID blockerId, UUID blockedId) {
        if (blockerId.equals(blockedId)) {
            throw new BadRequestException("You cannot block yourself.");
        }
        if (!userRepository.existsById(blockedId)) {
            throw new BadRequestException("User does not exist.");
        }
        if (!blockRepository.existsByBlockerIdAndBlockedId(blockerId, blockedId)) {
            blockRepository.save(new UserBlock(blockerId, blockedId));
        }
    }

    @Transactional
    public void unblock(UUID blockerId, UUID blockedId) {
        blockRepository.deleteByBlockerIdAndBlockedId(blockerId, blockedId);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listBlocked(UUID blockerId) {
        List<UUID> ids = blockRepository.findByBlockerId(blockerId).stream()
                .map(UserBlock::getBlockedId)
                .toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        return userRepository.findByIdIn(ids).stream().map(userMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public boolean isBlockedBetween(UUID a, UUID b) {
        return blockRepository.blockExistsBetween(a, b);
    }
}
