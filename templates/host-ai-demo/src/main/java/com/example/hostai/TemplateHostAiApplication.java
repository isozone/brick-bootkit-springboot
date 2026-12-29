package com.example.hostai;

import com.zqzqq.bootkits.ai.AiGateway;
import com.zqzqq.bootkits.ai.model.ChatResponse;
import com.zqzqq.bootkits.web.annotation.EnableBrickWeb;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 演示：宿主注入 {@link AiGateway}，直接把用户问题交给配置的模型作答。
 */
@SpringBootApplication
@EnableBrickWeb
@RestController
public class TemplateHostAiApplication {

    private final AiGateway aiGateway;

    public TemplateHostAiApplication(AiGateway aiGateway) {
        this.aiGateway = aiGateway;
    }

    @GetMapping("/ai/ask")
    public String ask(@RequestParam(defaultValue = "你好，做个自我介绍") String q) {
        ChatResponse response = aiGateway.chat(q);
        return response.content();
    }

    public static void main(String[] args) {
        SpringApplication.run(TemplateHostAiApplication.class, args);
    }
}
