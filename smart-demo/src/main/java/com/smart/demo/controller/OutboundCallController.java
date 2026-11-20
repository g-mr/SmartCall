package com.smart.demo.controller;

import com.qidiangk.smart.voice.realtime.api.DialRequest;
import com.qidiangk.smart.voice.realtime.api.OutboundCallReference;
import com.qidiangk.smart.voice.realtime.api.RealtimeConversations;
import com.smart.demo.config.DemoConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class OutboundCallController {

    private final RealtimeConversations conversations;
    private final DemoConfig demoConfig;
    @Value("${smart.demo.outbound-trunk}")
    private String trunk;


    public record OutboundRequest(@NotBlank @Pattern(regexp = "\\+?[0-9]{1,32}") String number) {
    }

    @PostMapping("/api/calls/outbound")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public OutboundCallReference dial(@Valid @RequestBody OutboundRequest request) {
        if (trunk.isBlank()) {
            throw new IllegalStateException("请配置 SMART_DEMO_OUTBOUND_TRUNK 为 Asterisk 的外线 PJSIP 中继名");
        }
        String channel = "PJSIP/" + request.number() + "@" + trunk;
        return conversations.dial(new DialRequest(channel), demoConfig.newConversation());
    }


}
