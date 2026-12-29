package com.example.oteldemo;

import com.zqzqq.bootkits.ai.AiGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * 演示：一次 AiGateway.chat 生成一条 brick.ai.request span；配合 application.yml 的 OTLP 导出，
 * 与上游（如 CosmosBot 传入的 traceparent）串联成端到端链路。
 */
@SpringBootApplication
public class OtelTracingApplication {

    private static final Logger log = LoggerFactory.getLogger(OtelTracingApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(OtelTracingApplication.class, args);
    }

    @Bean
    CommandLineRunner warmup(AiGateway aiGateway) {
        return args -> {
            String answer = aiGateway.chat("用一个词回答：OK?").content();
            log.info("AI answered: {}", answer);
        };
    }
}
