package com.example.chatbot.service.memoria;

import com.example.chatbot.repository.MensagemMemoriaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(JpaChatMemoryRepository.class)
class JpaChatMemoryRepositoryTest {

    @Autowired
    private JpaChatMemoryRepository chatMemoryRepository;

    @Autowired
    private MensagemMemoriaRepository mensagemMemoriaRepository;

    @Test
    @DisplayName("persiste e recupera mensagens do Spring AI em ordem cronologica preservando metadados")
    void persisteERecuperaComMetadados() {
        UserMessage pergunta = new UserMessage("Como abrir um chamado?");
        AssistantMessage resposta = AssistantMessage.builder()
                .content("Segundo as diretrizes oficiais...")
                .properties(Map.of(
                        JpaChatMemoryRepository.METADATA_DOCUMENTO, "Manual de Chamados",
                        JpaChatMemoryRepository.METADATA_SECAO, "Como abrir um chamado"))
                .build();
        SystemMessage sistema = new SystemMessage("Contexto operacional");

        chatMemoryRepository.saveAll("101", List.of(sistema, pergunta, resposta));

        List<Message> recuperadas = chatMemoryRepository.findByConversationId("101");
        assertThat(recuperadas).hasSize(3);
        assertThat(recuperadas).extracting(Message::getMessageType)
                .containsExactly(MessageType.SYSTEM, MessageType.USER, MessageType.ASSISTANT);
        assertThat(recuperadas.get(1).getText()).isEqualTo("Como abrir um chamado?");
        assertThat(recuperadas.get(2).getMetadata())
                .containsEntry(JpaChatMemoryRepository.METADATA_DOCUMENTO, "Manual de Chamados")
                .containsEntry(JpaChatMemoryRepository.METADATA_SECAO, "Como abrir um chamado");
    }

    @Test
    @DisplayName("MessageWindowChatMemory mantem apenas a janela configurada no banco JPA")
    void respeitaJanelaDeMensagensNoJpa() {
        ChatMemory memory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(chatMemoryRepository)
                .maxMessages(4)
                .build();

        memory.add("202", List.of(new UserMessage("P1"), new AssistantMessage("R1")));
        memory.add("202", List.of(new UserMessage("P2"), new AssistantMessage("R2")));
        memory.add("202", List.of(new UserMessage("P3"), new AssistantMessage("R3")));

        List<Message> janela = memory.get("202");
        assertThat(janela).extracting(Message::getText)
                .containsExactly("P2", "R2", "P3", "R3");
        assertThat(mensagemMemoriaRepository.countByConversationId("202")).isEqualTo(4);
    }

    @Test
    @DisplayName("isola conversas diferentes e limpa apenas a conversa encerrada")
    void isolaConversasELimpaIndividualmente() {
        chatMemoryRepository.saveAll("301", List.of(new UserMessage("Pergunta A")));
        chatMemoryRepository.saveAll("302", List.of(new UserMessage("Pergunta B")));

        assertThat(chatMemoryRepository.findConversationIds()).contains("301", "302");

        chatMemoryRepository.deleteByConversationId("301");

        assertThat(chatMemoryRepository.findByConversationId("301")).isEmpty();
        assertThat(chatMemoryRepository.findByConversationId("302"))
                .extracting(Message::getText)
                .containsExactly("Pergunta B");
    }
}
