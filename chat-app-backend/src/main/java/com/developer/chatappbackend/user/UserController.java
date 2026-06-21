package com.developer.chatappbackend.user;

import com.developer.chatappbackend.auth.AccountService;
import com.developer.chatappbackend.security.AuthPrincipal;
import com.developer.chatappbackend.security.CurrentUser;
import com.developer.chatappbackend.user.dto.ChangePasswordRequest;
import com.developer.chatappbackend.user.dto.MeResponse;
import com.developer.chatappbackend.user.dto.UpdateProfileRequest;
import com.developer.chatappbackend.user.dto.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final BlockService blockService;
    private final AccountService accountService;

    @GetMapping("/me")
    public MeResponse me(@CurrentUser AuthPrincipal principal) {
        return userService.getMe(principal.id());
    }

    @PostMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@CurrentUser AuthPrincipal principal,
                               @Valid @RequestBody ChangePasswordRequest request) {
        accountService.changePassword(principal.id(), request.currentPassword(), request.newPassword());
    }

    @PostMapping("/me/resend-verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendVerification(@CurrentUser AuthPrincipal principal) {
        accountService.resendVerification(principal.id());
    }

    @PatchMapping("/me")
    public MeResponse updateMe(@CurrentUser AuthPrincipal principal,
                               @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(principal.id(), request);
    }

    @PostMapping("/me/avatar")
    public MeResponse uploadAvatar(@CurrentUser AuthPrincipal principal,
                                   @RequestPart("file") MultipartFile file) {
        return userService.updateAvatar(principal.id(), file);
    }

    @GetMapping("/{id}")
    public UserResponse profile(@PathVariable UUID id) {
        return userService.getProfile(id);
    }

    @GetMapping("/search")
    public Page<UserResponse> search(@RequestParam("q") String query,
                                     @PageableDefault(size = 20) Pageable pageable) {
        return userService.search(query, pageable);
    }

    @PostMapping("/{id}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void block(@CurrentUser AuthPrincipal principal, @PathVariable UUID id) {
        blockService.block(principal.id(), id);
    }

    @DeleteMapping("/{id}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblock(@CurrentUser AuthPrincipal principal, @PathVariable UUID id) {
        blockService.unblock(principal.id(), id);
    }

    @GetMapping("/me/blocks")
    public List<UserResponse> blocks(@CurrentUser AuthPrincipal principal) {
        return blockService.listBlocked(principal.id());
    }
}
