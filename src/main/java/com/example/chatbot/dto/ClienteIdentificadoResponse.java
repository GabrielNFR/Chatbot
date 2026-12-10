package com.example.chatbot.dto;

import com.example.chatbot.model.enums.TipoIdentificador;

/**
 * Cliente reconhecido na identificacao (US 01). O CPF vai sempre mascarado; o
 * identificador usado tambem, para o front exibir sem guardar o valor cru.
 */
public record ClienteIdentificadoResponse(
        Long id,
        String nome,
        String cpfMascarado,
        IdentificadorUsado identificadorUsado) {

    public record IdentificadorUsado(TipoIdentificador tipo, String valorMascarado) {
    }
}
