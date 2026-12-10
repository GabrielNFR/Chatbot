package com.example.chatbot.dto;

import java.time.LocalDateTime;

/**
 * Contexto entregue ao atendente ao assumir a conversa (US 08): a conversa, o
 * motivo da transferência, a síntese do histórico e a ficha do cliente.
 *
 * <p>A transcrição completa continua em
 * {@code GET /api/conversas/{id}/mensagens}, que o painel já pagina.
 */
public record ContextoAtendimentoResponse(
        ConversaResumo conversa,
        String motivoTransferencia,
        SinteseConversa sintese,
        FichaClienteResponse cliente) {

    /**
     * @param ultimaMensagemDaCliente trecho da última mensagem escrita pela
     *        cliente — costuma ser o motivo do contato
     */
    public record SinteseConversa(
            long totalMensagens,
            LocalDateTime primeiraMensagemEm,
            LocalDateTime ultimaMensagemEm,
            String ultimaMensagemDaCliente) {
    }
}
