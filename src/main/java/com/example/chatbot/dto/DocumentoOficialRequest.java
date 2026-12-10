package com.example.chatbot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Documento enviado pela curadoria (US 09). O formato e o mesmo dos arquivos
 * versionados: primeira linha {@code # Titulo} e secoes {@code ## Assunto}.
 */
public record DocumentoOficialRequest(
        @NotBlank @Size(max = 200) String titulo,
        @NotBlank String conteudo) {
}
