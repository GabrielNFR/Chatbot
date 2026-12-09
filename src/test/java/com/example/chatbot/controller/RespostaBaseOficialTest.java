package com.example.chatbot.controller;

import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.DocumentoOficial;
import com.example.chatbot.model.Mensagem;
import com.example.chatbot.model.enums.RemetenteMensagem;
import com.example.chatbot.repository.ClienteRepository;
import com.example.chatbot.repository.ConversaRepository;
import com.example.chatbot.repository.DocumentoOficialRepository;
import com.example.chatbot.repository.MensagemRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US 02 — Resolução de Dúvidas via Base de Diretrizes Oficial (fluxo completo pela API). */
@SpringBootTest
@AutoConfigureMockMvc
class RespostaBaseOficialTest {

    private static final AtomicLong CPF = new AtomicLong(70000000000L);

    @Autowired MockMvc api;
    @Autowired ClienteRepository clientes;
    @Autowired ConversaRepository conversas;
    @Autowired MensagemRepository mensagens;
    @Autowired DocumentoOficialRepository documentos;
    @Autowired TransactionTemplate transacao;

    @Test
    @DisplayName("documentos oficiais versionados são carregados na inicialização")
    void baseCarregada() {
        assertThat(documentos.findByAtivoTrueOrderByIdAsc())
                .extracting(DocumentoOficial::getTitulo)
                .contains("Diretrizes de Atendimento ao Cliente", "Manual de Abertura e Acompanhamento de Chamados");
    }

    @Test
    @DisplayName("pergunta coberta pela base recebe resposta fundamentada com fonte")
    void respondeComBaseOficial() throws Exception {
        Long id = novaConversa();

        api.perform(post("/api/conversas/" + id + "/mensagens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conteudo\":\"Qual o horário de atendimento?\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.remetente").value("CLIENTE"))
                .andExpect(jsonPath("$.conteudo").value("Qual o horário de atendimento?"));

        List<Mensagem> historico = mensagens.findByConversaIdOrderByIdAsc(id);
        assertThat(historico).extracting(Mensagem::getRemetente)
                .containsExactly(RemetenteMensagem.CLIENTE, RemetenteMensagem.CHATBOT);
        assertThat(historico.getLast().getConteudo())
                .contains("das 8h às 18h")
                .contains("Fonte: Diretrizes de Atendimento ao Cliente › Horário de atendimento");

        api.perform(get("/api/conversas/" + id + "/mensagens"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[1].remetente").value("CHATBOT"));
    }

    @Test
    @DisplayName("pergunta sem correspondência recebe resposta transparente, sem inventar")
    void foraDaBase() throws Exception {
        Long id = novaConversa();

        enviar(id, "Qual a previsão do tempo para amanhã em Recife?");

        Mensagem resposta = mensagens.findByConversaIdOrderByIdAsc(id).getLast();
        assertThat(resposta.getRemetente()).isEqualTo(RemetenteMensagem.CHATBOT);
        assertThat(resposta.getConteudo())
                .startsWith("Não encontrei essa informação nas diretrizes oficiais")
                .doesNotContain("Fonte:");
    }

    @Test
    @DisplayName("documento revogado deixa de fundamentar respostas imediatamente")
    void documentoRevogado() throws Exception {
        DocumentoOficial privacidade = documentos.findByAtivoTrueOrderByIdAsc().stream()
                .filter(documento -> documento.getTitulo().startsWith("Política de Privacidade"))
                .findFirst()
                .orElseThrow();
        alterarAtivo(privacidade.getId(), false);
        try {
            Long id = novaConversa();
            enviar(id, "Quais são os direitos do titular dos dados pela LGPD?");

            assertThat(mensagens.findByConversaIdOrderByIdAsc(id).getLast().getConteudo())
                    .startsWith("Não encontrei");
        } finally {
            alterarAtivo(privacidade.getId(), true);
        }
    }

    @Test
    @DisplayName("na fila de atendimento humano a assistente não responde")
    void silencioNaFilaHumana() throws Exception {
        Long id = novaConversa();
        api.perform(post("/api/conversas/" + id + "/transferencia")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Quero falar com uma pessoa\"}"))
                .andExpect(status().isOk());

        enviar(id, "Qual o horário de atendimento?");

        assertThat(mensagens.findByConversaIdOrderByIdAsc(id)).extracting(Mensagem::getRemetente)
                .containsExactly(RemetenteMensagem.SISTEMA, RemetenteMensagem.CLIENTE);
    }

    private void enviar(Long conversaId, String texto) throws Exception {
        api.perform(post("/api/conversas/" + conversaId + "/mensagens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conteudo\":\"" + texto + "\"}"))
                .andExpect(status().isCreated());
    }

    private Long novaConversa() {
        return transacao.execute(status -> {
            String cpf = String.valueOf(CPF.incrementAndGet());
            Cliente cliente = clientes.save(new Cliente("Mariana Souza", cpf, cpf + "@exemplo.com", null));
            return conversas.save(cliente.iniciarConversa("WEB")).getId();
        });
    }

    private void alterarAtivo(Long documentoId, boolean ativo) {
        transacao.executeWithoutResult(status -> {
            DocumentoOficial documento = documentos.findById(documentoId).orElseThrow();
            if (ativo) {
                documento.reativar();
            } else {
                documento.revogar();
            }
        });
    }
}
