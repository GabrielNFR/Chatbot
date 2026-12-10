package com.example.chatbot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Dados coletados pelo assistente para abertura de uma solicitacao (US 06).
 *
 * <p>Nao recebe o cliente: ele e derivado da conversa informada na rota, do
 * mesmo modo que o {@code POST} de mensagem nao aceita remetente. Isso impede
 * que a tela registre solicitacao em nome de outra pessoa.
 */
public record NovaSolicitacaoRequest(@NotBlank @Size(max = 1000) String descricao) {
}
