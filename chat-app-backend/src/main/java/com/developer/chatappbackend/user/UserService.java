package com.developer.chatappbackend.user;

import com.developer.chatappbackend.attachment.storage.StorageService;
import com.developer.chatappbackend.exception.Exceptions.BadRequestException;
import com.developer.chatappbackend.exception.Exceptions.ConflictException;
import com.developer.chatappbackend.exception.Exceptions.NotFoundException;
import com.developer.chatappbackend.user.dto.MeResponse;
import com.developer.chatappbackend.user.dto.UpdateProfileRequest;
import com.developer.chatappbackend.user.dto.UserResponse;
import com.developer.chatappbackend.user.entity.User;
import com.developer.chatappbackend.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final Set<String> IMAGE_TYPES =
            Set.of("image/png", "image/jpeg", "image/gif", "image/webp");

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final StorageService storageService;

    @Transactional(readOnly = true)
    public User requireUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("User not found."));
    }

    @Transactional(readOnly = true)
    public MeResponse getMe(UUID userId) {
        return userMapper.toMe(requireUser(userId));
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(UUID id) {
        return userMapper.toResponse(requireUser(id));
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> search(String query, Pageable pageable) {
        String q = query == null ? "" : query.trim();
        if (q.length() < 2) {
            throw new BadRequestException("Search query must be at least 2 characters.");
        }
        return userRepository.search(q, pageable).map(userMapper::toResponse);
    }

    @Transactional
    public MeResponse updateProfile(UUID userId, UpdateProfileRequest req) {
        User user = requireUser(userId);
        if (StringUtils.hasText(req.displayName())) {
            user.setDisplayName(req.displayName().trim());
        }
        if (StringUtils.hasText(req.username()) && !req.username().equalsIgnoreCase(user.getUsername())) {
            if (userRepository.existsByUsernameIgnoreCase(req.username())) {
                throw new ConflictException("Username is already taken.");
            }
            user.setUsername(req.username());
        }
        return userMapper.toMe(user);
    }

    @Transactional
    public MeResponse updateAvatar(UUID userId, MultipartFile file) {
        if (file == null || file.isEmpty() || !IMAGE_TYPES.contains(file.getContentType())) {
            throw new BadRequestException("Avatar must be a PNG, JPEG, GIF or WEBP image.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception e) {
            throw new BadRequestException("Could not read uploaded image.");
        }
        User user = requireUser(userId);
        StorageService.Stored stored =
                storageService.store(bytes, file.getOriginalFilename(), file.getContentType());
        user.setProfilePicture(storageService.publicUrl(stored.storageKey()));
        return userMapper.toMe(user);
    }
}
