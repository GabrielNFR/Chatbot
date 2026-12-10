package com.example.chatbot.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US 09: a persona do assistente e editavel pela curadoria, sem alterar codigo.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PersonaAssistenteTest {

    @Autowired MockMvc api;

    private static final String NOVA_PERSONA = """
            {
              "nome": "Sofia",
              "papel": "assistente de suporte do RH",
              "tom": "formal e direto",
              "instrucoes": "Responda apenas sobre politicas de pessoal. Cite sempre o documento usado."
            }
            """;

    @Test
    void personaPadraoPodeSerConsultadaEAlterada() throws Exception {
        api.perform(get("/api/persona"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").isNotEmpty())
                .andExpect(jsonPath("$.instrucoes").isNotEmpty());

        api.perform(put("/api/persona")
                        .contentType(MediaType.APPLICATION_JSON).content(NOVA_PERSONA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Sofia"))
                .andExpect(jsonPath("$.tom").value("formal e direto"));

        // A alteracao persiste e passa a ser a persona vigente.
        api.perform(get("/api/persona"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Sofia"))
                .andExpect(jsonPath("$.papel").value("assistente de suporte do RH"));
    }

    @Test
    void rejeitaPersonaIncompleta() throws Exception {
        api.perform(put("/api/persona")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"\",\"papel\":\"x\",\"tom\":\"y\",\"instrucoes\":\"z\"}"))
                .andExpect(status().isBadRequest());
    }
}
