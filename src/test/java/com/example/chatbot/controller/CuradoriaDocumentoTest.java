package com.example.chatbot.controller;

import com.example.chatbot.service.conhecimento.BaseConhecimentoService;
import com.example.chatbot.service.conhecimento.TrechoRelevante;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US 09: curadoria de conteudo — gestores alteram a base oficial pela API e a
 * mudanca vale imediatamente para as respostas (US 02).
 */
@SpringBootTest
@AutoConfigureMockMvc
class CuradoriaDocumentoTest {

    @Autowired MockMvc api;
    @Autowired BaseConhecimentoService baseConhecimento;

    private static final String DOCUMENTO = """
            {
              "titulo": "Politica de estacionamento interno",
              "conteudo": "# Politica de estacionamento interno\\n\\n## Uso do estacionamento\\n\\nO estacionamento do predio fica liberado para servidores ate as dezenove horas."
            }
            """;

    @Test
    void criarAtualizarRevogarEReativarAlteraAsRespostas() throws Exception {
        String criado = api.perform(post("/api/documentos")
                        .contentType(MediaType.APPLICATION_JSON).content(DOCUMENTO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ativo").value(true))
                .andReturn().getResponse().getContentAsString();

        long id = Long.parseLong(criado.replaceAll(".*\"id\":(\\d+).*", "$1"));

        // Antes de revogar, o documento participa da busca da US 02.
        assertThat(documentosEncontrados("estacionamento liberado"))
                .contains("Politica de estacionamento interno");

        api.perform(post("/api/documentos/" + id + "/revogar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        assertThat(documentosEncontrados("estacionamento liberado"))
                .doesNotContain("Politica de estacionamento interno");

        api.perform(post("/api/documentos/" + id + "/reativar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true));

        assertThat(documentosEncontrados("estacionamento liberado"))
                .contains("Politica de estacionamento interno");

        String atualizado = DOCUMENTO.replace("dezenove", "vinte e duas");
        api.perform(put("/api/documentos/" + id)
                        .contentType(MediaType.APPLICATION_JSON).content(atualizado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo")
                        .value(org.hamcrest.Matchers.containsString("vinte e duas")));

        api.perform(get("/api/documentos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").isNotEmpty());
    }

    @Test
    void rejeitaDocumentoInvalidoENaoEncontrado() throws Exception {
        api.perform(post("/api/documentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"  \",\"conteudo\":\"x\"}"))
                .andExpect(status().isBadRequest());

        api.perform(get("/api/documentos/999999"))
                .andExpect(status().isNotFound());
    }

    /** Titulos dos documentos que a busca da US 02 usa para responder. */
    private List<String> documentosEncontrados(String pergunta) {
        return baseConhecimento.buscar(pergunta).stream()
                .map(TrechoRelevante::documento)
                .toList();
    }
}
