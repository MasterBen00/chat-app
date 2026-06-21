package com.developer.chatappbackend.call;

import com.developer.chatappbackend.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Hands the browser the ICE (STUN/TURN) servers to use for peer connections. */
@RestController
@RequestMapping("/api/v1/calls")
@RequiredArgsConstructor
public class IceServerController {

    private final AppProperties props;

    @GetMapping("/ice-servers")
    public List<AppProperties.Webrtc.IceServer> iceServers() {
        return props.webrtc() == null ? List.of() : props.webrtc().iceServers();
    }
}
