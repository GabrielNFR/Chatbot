package com.example.chatbot.dto;

import com.example.chatbot.model.DocumentoOficial;

import java.time.LocalDateTime;

/** Item da listagem de curadoria — sem o conteudo, que pode ser extenso. */
public record DocumentoOficialResumo(
        Long id,
        String titulo,
        boolean ativo,
        LocalDateTime atualizadoEm) {

    public static DocumentoOficialResumo de(DocumentoOficial documento) {
        return new DocumentoOficialResumo(
                documento.getId(),
                documento.getTitulo(),
                documento.estaAtivo(),
                documento.getAtualizadoEm());
    }
}
