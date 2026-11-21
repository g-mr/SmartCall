package com.smart.demo.controller;

import com.qidiangk.smart.voice.realtime.api.DialRequest;
import com.qidiangk.smart.voice.realtime.api.OutboundCallReference;
import com.qidiangk.smart.voice.realtime.api.RealtimeConversations;
import com.smart.demo.config.DemoConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class OutboundCallController {

    private final RealtimeConversations conversations;
    private final DemoConfig demoConfig;


    public record OutboundRequest(@NotBlank String number) {
    }

    @PostMapping("/api/calls/outbound")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public OutboundCallReference dial(@Valid @RequestBody OutboundRequest request) {
        String channel = "PJSIP/" + request.number() + "@" + 1001;
        return conversations.dial(new DialRequest(channel), demoConfig.newConversation());
    }

}
