package com.example.chatbot.config;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Configura a memória de sessão do Spring AI ({@link ChatMemory}) com janela
 * deslizante persistida em JPA e habilita o agendamento de encerramento por
 * inatividade (US 03).
 */
@Configuration
public class ChatMemoryConfig {

    @Bean
    public ChatMemory chatMemory(
            ChatMemoryRepository chatMemoryRepository,
            @Value("${app.sessao.memoria.max-mensagens:20}") int maxMensagens) {
        if (maxMensagens < 2) {
            throw new IllegalArgumentException("app.sessao.memoria.max-mensagens deve ser ao menos 2.");
        }
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(chatMemoryRepository)
                .maxMessages(maxMensagens)
                .build();
    }

    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(
            name = "app.sessao.encerramento-automatico.ativo",
            havingValue = "true",
            matchIfMissing = true)
    static class SessaoSchedulingConfig {
    }
}
