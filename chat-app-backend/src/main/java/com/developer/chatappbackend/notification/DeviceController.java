package com.developer.chatappbackend.notification;

import com.developer.chatappbackend.security.AuthPrincipal;
import com.developer.chatappbackend.security.CurrentUser;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/** Clients register their push token here after login (and remove it on logout). */
@RestController
@RequestMapping("/api/v1/users/me/devices")
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceTokenService deviceTokenService;

    public record RegisterDeviceRequest(@NotBlank String token, @NotNull Platform platform) {}

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void register(@CurrentUser AuthPrincipal principal, @Valid @RequestBody RegisterDeviceRequest req) {
        deviceTokenService.register(principal.id(), req.token(), req.platform());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unregister(@CurrentUser AuthPrincipal principal, @RequestParam("token") String token) {
        deviceTokenService.unregister(principal.id(), token);
    }
}
