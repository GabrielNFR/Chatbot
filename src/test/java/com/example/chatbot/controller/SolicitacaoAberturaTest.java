package com.example.chatbot.controller;

import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.Conversa;
import com.example.chatbot.model.enums.RemetenteMensagem;
import com.example.chatbot.repository.ClienteRepository;
import com.example.chatbot.repository.ConversaRepository;
import com.example.chatbot.repository.MensagemRepository;
import com.example.chatbot.repository.SolicitacaoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US 06: abertura e registro assistido de solicitacoes.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SolicitacaoAberturaTest {

    @Autowired MockMvc api;
    @Autowired ClienteRepository clientes;
    @Autowired ConversaRepository conversas;
    @Autowired MensagemRepository mensagens;
    @Autowired SolicitacaoRepository solicitacoes;
    @Autowired TransactionTemplate transacao;

    private Long novaConversa(String sufixoCpf, String email) {
        return transacao.execute(status -> {
            Cliente cliente = clientes.save(
                    new Cliente("Mariana " + sufixoCpf, sufixoCpf, email, null));
            Conversa conversa = conversas.save(cliente.iniciarConversa("WEB"));
            return conversa.getId();
        });
    }

    @Test
    void abreSolicitacaoComProtocoloEConfirmaNoHistorico() throws Exception {
        Long id = novaConversa("00000000187", "us06.a@example.com");

        api.perform(post("/api/conversas/" + id + "/solicitacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descricao\":\"Preciso de acesso ao sistema de folha\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.protocolo").value(
                        org.hamcrest.Matchers.matchesPattern("\\d{4}-\\d{5}")))
                .andExpect(jsonPath("$.status").value("ABERTA"))
                .andExpect(jsonPath("$.estimativaRetorno").value(
                        org.hamcrest.Matchers.containsString("dias úteis")))
                .andExpect(jsonPath("$.prazoPrevisto").isNotEmpty());

        // A confirmacao entra no historico como CHATBOT, comecando pelo protocolo,
        // que e o gancho que a US 05 usa para responder "e qual o prazo disso?".
        var historico = mensagens.findByConversaIdOrderByIdAsc(id);
        assertThat(historico).extracting(m -> m.getRemetente())
                .containsExactly(RemetenteMensagem.CHATBOT);
        assertThat(historico.getFirst().getConteudo())
                .startsWith("Protocolo: ")
                .contains("registrada com sucesso");

        api.perform(get("/api/conversas/" + id + "/mensagens"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].remetente").value("CHATBOT"));
    }

    @Test
    void cadaSolicitacaoRecebeProtocoloDistinto() throws Exception {
        Long id = novaConversa("00000000268", "us06.b@example.com");
        String corpo = "{\"descricao\":\"Solicitação de atualização cadastral\"}";

        String primeiro = api.perform(post("/api/conversas/" + id + "/solicitacoes")
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String segundo = api.perform(post("/api/conversas/" + id + "/solicitacoes")
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        assertThat(primeiro).isNotEqualTo(segundo);
        assertThat(solicitacoes.count()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void rejeitaDescricaoVazia() throws Exception {
        Long id = novaConversa("00000000349", "us06.c@example.com");

        api.perform(post("/api/conversas/" + id + "/solicitacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descricao\":\"   \"}"))
                .andExpect(status().isBadRequest());

        api.perform(post("/api/conversas/" + id + "/solicitacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        assertThat(mensagens.findByConversaIdOrderByIdAsc(id)).isEmpty();
    }

    @Test
    void rejeitaConversaEncerrada() throws Exception {
        Long id = novaConversa("00000000420", "us06.d@example.com");

        api.perform(post("/api/conversas/" + id + "/encerrar"))
                .andExpect(status().isOk());

        api.perform(post("/api/conversas/" + id + "/solicitacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descricao\":\"Ainda preciso de ajuda\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void registraSemFalarComOAssistenteQuandoHaAtendenteHumano() throws Exception {
        Long id = novaConversa("00000000501", "us06.e@example.com");

        api.perform(post("/api/conversas/" + id + "/transferencia")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Cliente pediu atendimento humano\"}"))
                .andExpect(status().isOk());

        api.perform(post("/api/conversas/" + id + "/solicitacoes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descricao\":\"Solicitação aberta durante o atendimento\"}"))
                .andExpect(status().isCreated());

        // Sem mensagem do bot: so a de SISTEMA da transferencia existe no historico.
        List<RemetenteMensagem> remetentes = mensagens
                .findByConversaIdOrderByIdAsc(id)
                .stream()
                .map(m -> m.getRemetente())
                .toList();

        assertThat(remetentes).doesNotContain(RemetenteMensagem.CHATBOT);
    }
}
