package com.example.chatbot.service.memoria;

import com.example.chatbot.model.MensagemMemoria;
import com.example.chatbot.repository.MensagemMemoriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Implementação de {@link ChatMemoryRepository} do Spring AI persistida via
 * Spring Data JPA (US 03).
 *
 * <p>Mantém a janela de memória de cada sessão em banco relacional
 * ({@code tb_memoria_chat}), preservando o contexto entre requisições e
 * reinicializações da aplicação.
 */
@Repository
@RequiredArgsConstructor
public class JpaChatMemoryRepository implements ChatMemoryRepository {

    public static final String METADATA_DOCUMENTO = "documentoReferencia";
    public static final String METADATA_SECAO = "secaoReferencia";

    private final MensagemMemoriaRepository repositorio;

    @Override
    @Transactional(readOnly = true)
    public List<String> findConversationIds() {
        return repositorio.listarConversationIds();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Message> findByConversationId(String conversationId) {
        Assert.hasText(conversationId, "conversationId cannot be null or empty");
        return repositorio.findByConversationIdOrderByIdAsc(conversationId).stream()
                .map(JpaChatMemoryRepository::paraMensagemSpringAi)
                .toList();
    }

    @Override
    @Transactional
    public void saveAll(String conversationId, List<Message> messages) {
        Assert.hasText(conversationId, "conversationId cannot be null or empty");
        Assert.notNull(messages, "messages cannot be null");
        Assert.noNullElements(messages, "messages cannot contain null elements");

        repositorio.deleteByConversationId(conversationId);

        if (messages.isEmpty()) {
            return;
        }

        List<MensagemMemoria> entidades = messages.stream()
                .map(mensagem -> paraEntidade(conversationId, mensagem))
                .toList();
        repositorio.saveAll(entidades);
    }

    @Override
    @Transactional
    public void deleteByConversationId(String conversationId) {
        Assert.hasText(conversationId, "conversationId cannot be null or empty");
        repositorio.deleteByConversationId(conversationId);
    }

    private static MensagemMemoria paraEntidade(String conversationId, Message mensagem) {
        Map<String, Object> metadata = mensagem.getMetadata();
        String documento = extrairTexto(metadata, METADATA_DOCUMENTO);
        String secao = extrairTexto(metadata, METADATA_SECAO);
        String texto = mensagem.getText();
        return new MensagemMemoria(conversationId, mensagem.getMessageType(), texto, documento, secao);
    }

    private static Message paraMensagemSpringAi(MensagemMemoria entidade) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        if (entidade.getDocumentoReferencia() != null) {
            metadata.put(METADATA_DOCUMENTO, entidade.getDocumentoReferencia());
        }
        if (entidade.getSecaoReferencia() != null) {
            metadata.put(METADATA_SECAO, entidade.getSecaoReferencia());
        }

        return switch (entidade.getTipo()) {
            case USER -> UserMessage.builder()
                    .text(entidade.getConteudo())
                    .metadata(metadata)
                    .build();
            case ASSISTANT -> AssistantMessage.builder()
                    .content(entidade.getConteudo())
                    .properties(metadata)
                    .build();
            case SYSTEM -> SystemMessage.builder()
                    .text(entidade.getConteudo())
                    .metadata(metadata)
                    .build();
            default -> AssistantMessage.builder()
                    .content(entidade.getConteudo())
                    .properties(metadata)
                    .build();
        };
    }

    private static String extrairTexto(Map<String, Object> metadata, String chave) {
        if (metadata == null) {
            return null;
        }
        Object valor = metadata.get(chave);
        return valor instanceof String texto && !texto.isBlank() ? texto : null;
    }
}
