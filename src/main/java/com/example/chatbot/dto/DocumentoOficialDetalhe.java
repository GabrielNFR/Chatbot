package com.example.chatbot.dto;

import com.example.chatbot.model.DocumentoOficial;

import java.time.LocalDateTime;

public record DocumentoOficialDetalhe(
        Long id,
        String titulo,
        String conteudo,
        boolean ativo,
        LocalDateTime atualizadoEm) {

    public static DocumentoOficialDetalhe de(DocumentoOficial documento) {
        return new DocumentoOficialDetalhe(
                documento.getId(),
                documento.getTitulo(),
                documento.getConteudo(),
                documento.estaAtivo(),
                documento.getAtualizadoEm());
    }
}
