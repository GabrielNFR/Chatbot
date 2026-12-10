package com.example.chatbot.controller;

import com.example.chatbot.model.Cliente;
import com.example.chatbot.repository.ClienteRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US 01: acolhimento e identificacao da usuaria.
 *
 * <p>Os CPFs usados sao validos pelos digitos verificadores, porque o servidor
 * revalida o formato — nao basta ter 11 digitos.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AcolhimentoIdentificacaoTest {

    @Autowired MockMvc api;
    @Autowired ClienteRepository clientes;

    private Cliente novoCliente(String nome, String cpf, String email, String codigo) {
        Cliente cliente = new Cliente(nome, cpf, email, null);
        cliente.alterarCodigoAcesso(codigo);
        return clientes.save(cliente);
    }

    private String identificar(String tipo, String valor) throws Exception {
        return api.perform(post("/api/identificacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"" + tipo + "\",\"valor\":\"" + valor + "\"}"))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void acolhimentoTrazAPersonaEOsIdentificadores() throws Exception {
        api.perform(get("/api/acolhimento"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistente.nome").isNotEmpty())
                .andExpect(jsonPath("$.mensagens").isNotEmpty())
                .andExpect(jsonPath("$.canal").value("WEB"))
                .andExpect(jsonPath("$.requerIdentificacao").value(true))
                // CPF, e-mail e codigo de acesso, nesta ordem.
                .andExpect(jsonPath("$.identificadores[0].tipo").value("CPF"))
                .andExpect(jsonPath("$.identificadores[1].tipo").value("EMAIL"))
                .andExpect(jsonPath("$.identificadores[2].tipo").value("CODIGO"));
    }

    @Test
    void identificaPorCpfEmailECodigoComValorMascarado() throws Exception {
        Cliente cliente = novoCliente(
                "Ana Paula Ribeiro", "16899535009", "ana.ribeiro@exemplo.com", "ANAPAULA2026");

        String porCpf = identificar("CPF", "168.995.350-09");
        assertThat(porCpf).contains("\"id\":" + cliente.getId())
                .contains("Ana Paula Ribeiro")
                .contains("\"cpfMascarado\":\"***.***.***-09\"")
                .contains("\"valorMascarado\":\"***.***.***-09\"");

        String porEmail = identificar("EMAIL", "ANA.RIBEIRO@EXEMPLO.COM");
        assertThat(porEmail).contains("\"id\":" + cliente.getId())
                .contains("\"tipo\":\"EMAIL\"")
                .doesNotContain("ana.ribeiro@exemplo.com");

        String porCodigo = identificar("CODIGO", "anapaula2026");
        assertThat(porCodigo).contains("\"id\":" + cliente.getId())
                .contains("\"tipo\":\"CODIGO\"")
                .doesNotContain("ANAPAULA2026");
    }

    @Test
    void recusaIdentificadorComFormatoInvalido() throws Exception {
        api.perform(post("/api/identificacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"CPF\",\"valor\":\"123.456.789-00\"}"))
                .andExpect(status().isBadRequest());

        api.perform(post("/api/identificacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"EMAIL\",\"valor\":\"sem-arroba\"}"))
                .andExpect(status().isBadRequest());

        api.perform(post("/api/identificacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"CODIGO\",\"valor\":\"ab\"}"))
                .andExpect(status().isBadRequest());

        api.perform(post("/api/identificacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"CPF\",\"valor\":\"\"}"))
                .andExpect(status().isBadRequest());

        // CPF repetido (111.111.111-11) tem formato de 11 digitos mas falha no digito verificador.
        api.perform(post("/api/identificacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"CPF\",\"valor\":\"11111111111\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void identificadorValidoSemCadastroResponde404() throws Exception {
        api.perform(post("/api/identificacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"CPF\",\"valor\":\"390.533.447-05\"}"))
                .andExpect(status().isNotFound());

        api.perform(post("/api/identificacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"EMAIL\",\"valor\":\"ninguem@exemplo.com\"}"))
                .andExpect(status().isNotFound());

        api.perform(post("/api/identificacao")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"CODIGO\",\"valor\":\"NAOEXISTE2026\"}"))
                .andExpect(status().isNotFound());
    }
}
