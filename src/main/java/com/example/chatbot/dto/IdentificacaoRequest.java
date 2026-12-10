package com.example.chatbot.dto;

import com.example.chatbot.model.enums.TipoIdentificador;
import jakarta.validation.constraints.NotNull;

/**
 * Identificacao enviada pela tela de acolhimento (US 01).
 *
 * <p>O valor nao usa {@code @NotBlank} de proposito: vazio e um erro de
 * formato tratado pelo servico, com a mensagem certa por tipo.
 */
public record IdentificacaoRequest(
        @NotNull TipoIdentificador tipo,
        String valor) {
}
