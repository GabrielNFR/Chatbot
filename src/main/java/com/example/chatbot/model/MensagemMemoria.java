package com.example.chatbot.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.springframework.ai.chat.messages.MessageType;

import java.time.LocalDateTime;

/**
 * Registro persistido da janela de memória conversacional ({@code ChatMemory}
 * do Spring AI) por sessão de conversa (US 03).
 */
@Entity
@Table(
        name = "tb_memoria_chat",
        indexes = @Index(name = "idx_memoria_chat_conversation_id", columnList = "conversation_id"))
public class MensagemMemoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conversation_id", nullable = false, length = 100, updatable = false)
    private String conversationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20, updatable = false)
    private MessageType tipo;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String conteudo;

    @Column(name = "documento_referencia", length = 200)
    private String documentoReferencia;

    @Column(name = "secao_referencia", length = 200)
    private String secaoReferencia;

    @Column(name = "registrada_em", nullable = false, updatable = false)
    private LocalDateTime registradaEm;

    protected MensagemMemoria() {
    }

    public MensagemMemoria(
            String conversationId,
            MessageType tipo,
            String conteudo,
            String documentoReferencia,
            String secaoReferencia) {
        if (conversationId == null || conversationId.isBlank()) {
            throw new IllegalArgumentException("O identificador da conversa e obrigatorio.");
        }
        if (tipo == null) {
            throw new IllegalArgumentException("O tipo da mensagem de memoria e obrigatorio.");
        }
        if (conteudo == null || conteudo.isBlank()) {
            throw new IllegalArgumentException("O conteudo da mensagem de memoria e obrigatorio.");
        }
        this.conversationId = conversationId.strip();
        this.tipo = tipo;
        this.conteudo = conteudo.strip();
        this.documentoReferencia = normalizarOpcional(documentoReferencia, 200);
        this.secaoReferencia = normalizarOpcional(secaoReferencia, 200);
        this.registradaEm = LocalDateTime.now();
    }

    private static String normalizarOpcional(String valor, int limite) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String limpo = valor.strip();
        return limpo.length() <= limite ? limpo : limpo.substring(0, limite);
    }

    public Long getId() {
        return id;
    }

    public String getConversationId() {
        return conversationId;
    }

    public MessageType getTipo() {
        return tipo;
    }

    public String getConteudo() {
        return conteudo;
    }

    public String getDocumentoReferencia() {
        return documentoReferencia;
    }

    public String getSecaoReferencia() {
        return secaoReferencia;
    }

    public LocalDateTime getRegistradaEm() {
        return registradaEm;
    }
}
