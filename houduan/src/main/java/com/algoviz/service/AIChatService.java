package com.algoviz.service;

import com.algoviz.dto.ChatRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.HttpURLConnection;

@Service
public class AIChatService {

    @Autowired
    private AIConfigService aiConfigService;

    @Autowired
    private AIRequestService aiRequestService;

    public HttpURLConnection chat(ChatRequest chatRequest, boolean stream) throws Exception {
        return chat(chatRequest, stream, null);
    }

    public HttpURLConnection chat(ChatRequest chatRequest, boolean stream, Integer readTimeoutMillis) throws Exception {
        AIConfigService.EffectiveConfig config = aiConfigService.getEffectiveConfig();
        return aiRequestService.createChatCompletion(config, chatRequest.getMessages(), stream, null, false, readTimeoutMillis);
    }
}
