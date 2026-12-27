package com.snack.api.qa;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * DeepSeek Chat API 客户端（OpenAI 兼容接口）。
 */
@Component
public class DeepSeekClient {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekClient.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.deepseek.base-url:https://api.deepseek.com}")
    private String baseUrl;

    @Value("${app.deepseek.api-key:}")
    private String apiKey;

    @Value("${app.deepseek.model:deepseek-chat}")
    private String model;

    public DeepSeekClient(RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.trim().isEmpty();
    }

    public Optional<String> chat(String systemPrompt, String userPrompt) {
        if (!isConfigured()) {
            return Optional.empty();
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey.trim());

            List<Map<String, String>> messages = new ArrayList<Map<String, String>>();
            Map<String, String> system = new LinkedHashMap<String, String>();
            system.put("role", "system");
            system.put("content", systemPrompt);
            messages.add(system);
            Map<String, String> user = new LinkedHashMap<String, String>();
            user.put("role", "user");
            user.put("content", userPrompt);
            messages.add(user);

            Map<String, Object> body = new LinkedHashMap<String, Object>();
            body.put("model", model);
            body.put("messages", messages);
            body.put("temperature", 0.2);
            body.put("stream", false);

            String url = baseUrl.endsWith("/") ? baseUrl + "chat/completions" : baseUrl + "/chat/completions";
            ResponseEntity<String> response = restTemplate.exchange(
                    url, HttpMethod.POST, new HttpEntity<Map<String, Object>>(body, headers), String.class);
            String responseBody = response.getBody();
            if (responseBody == null || responseBody.trim().isEmpty()) {
                log.warn("DeepSeek 返回内容为空，降级为本地规则解读");
                return Optional.empty();
            }
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || content.isNull() || content.asText().trim().isEmpty()) {
                String error = root.path("error").path("message").asText("");
                log.warn("DeepSeek 响应异常，降级为本地规则解读：{}", error);
                return Optional.empty();
            }
            return Optional.of(content.asText().trim());
        } catch (Exception e) {
            log.warn("DeepSeek 调用失败，降级为本地规则解读：{}", e.getMessage());
            return Optional.empty();
        }
    }
}
