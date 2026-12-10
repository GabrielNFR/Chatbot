package com.example.chatbot.controller;

import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.Conversa;
import com.example.chatbot.model.Solicitacao;
import com.example.chatbot.model.enums.RemetenteMensagem;
import com.example.chatbot.model.enums.StatusSolicitacao;
import com.example.chatbot.repository.ClienteRepository;
import com.example.chatbot.repository.ConversaRepository;
import com.example.chatbot.repository.SolicitacaoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US 08: contextualizacao e sintese para o atendente.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ContextoAtendimentoTest {

    @Autowired MockMvc api;
    @Autowired ClienteRepository clientes;
    @Autowired ConversaRepository conversas;
    @Autowired SolicitacaoRepository solicitacoes;
    @Autowired TransactionTemplate transacao;

    @Test
    void entregaFichaSinteseEMotivoDaTransferencia() throws Exception {

        Long conversaAtual = transacao.execute(status -> {

            Cliente cliente = clientes.save(new Cliente(
                    "Helena Duarte", "00000000999", "helena.duarte@exemplo.com", "(41) 95555-4444"));

            // Conversa anterior, ja encerrada: entra no historico, nao na atual.
            Conversa anterior = cliente.iniciarConversa("WEB");
            anterior.registrarMensagem(RemetenteMensagem.CLIENTE, "Duvida sobre o holerite.");
            conversas.save(anterior);
            anterior.encerrar();

            Conversa atual = cliente.iniciarConversa("WHATSAPP");
            atual.registrarMensagem(RemetenteMensagem.CLIENTE,
                    "Quero falar com uma pessoa sobre o meu ponto.");
            conversas.save(atual);

            solicitacoes.save(new Solicitacao("US08-0001", cliente,
                    "Correcao do ponto de marco", LocalDateTime.now().plusDays(5)));

            Solicitacao resolvida = new Solicitacao("US08-0002", cliente,
                    "Segunda via do holerite", LocalDateTime.now());
            resolvida.atualizarStatus(StatusSolicitacao.RESOLVIDA);
            solicitacoes.save(resolvida);

            atual.transferirParaAtendimentoHumano("Cliente pediu atendimento humano.");

            return atual.getId();
        });

        api.perform(get("/api/conversas/" + conversaAtual + "/contexto"))
                .andExpect(status().isOk())
                // A conversa e o motivo do contato.
                .andExpect(jsonPath("$.conversa.id").value(conversaAtual))
                .andExpect(jsonPath("$.conversa.status").value("AGUARDANDO_ATENDIMENTO_HUMANO"))
                .andExpect(jsonPath("$.motivoTransferencia").value("Cliente pediu atendimento humano."))
                // Sintese: o que a cliente pediu e quantas mensagens existem.
                .andExpect(jsonPath("$.sintese.totalMensagens").value(1))
                .andExpect(jsonPath("$.sintese.primeiraMensagemEm").isNotEmpty())
                .andExpect(jsonPath("$.sintese.ultimaMensagemDaCliente")
                        .value("Quero falar com uma pessoa sobre o meu ponto."))
                // Ficha consolidada: identificacao sempre mascarada.
                .andExpect(jsonPath("$.cliente.nome").value("Helena Duarte"))
                .andExpect(jsonPath("$.cliente.cpfMascarado").value("***.***.***-99"))
                .andExpect(jsonPath("$.cliente.email").value("helena.duarte@exemplo.com"))
                .andExpect(jsonPath("$.cliente.telefone").value("(41) 95555-4444"))
                .andExpect(jsonPath("$.cliente.clienteDesde").isNotEmpty())
                .andExpect(jsonPath("$.cliente.totalConversas").value(2))
                .andExpect(jsonPath("$.cliente.conversasAnteriores").value(1))
                .andExpect(jsonPath("$.cliente.totalSolicitacoes").value(2))
                .andExpect(jsonPath("$.cliente.solicitacoesPendentes").value(1))
                .andExpect(jsonPath("$.cliente.ultimasConversas", hasSize(2)))
                .andExpect(jsonPath("$.cliente.ultimasSolicitacoes", hasSize(2)));
    }

    @Test
    void conversaSemMensagensTemSinteseVaziaSemQuebrar() throws Exception {

        Long conversaId = transacao.execute(status -> {
            Cliente cliente = clientes.save(new Cliente(
                    "Igor Mendes", "00000000811", "igor.mendes@exemplo.com", null));
            return conversas.save(cliente.iniciarConversa("WEB")).getId();
        });

        api.perform(get("/api/conversas/" + conversaId + "/contexto"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sintese.totalMensagens").value(0))
                .andExpect(jsonPath("$.sintese.ultimaMensagemDaCliente").doesNotExist())
                .andExpect(jsonPath("$.cliente.totalConversas").value(1))
                .andExpect(jsonPath("$.cliente.conversasAnteriores").value(0))
                .andExpect(jsonPath("$.cliente.totalSolicitacoes").value(0));
    }

    @Test
    void conversaInexistenteResponde404() throws Exception {
        api.perform(get("/api/conversas/999999/contexto"))
                .andExpect(status().isNotFound());
    }
}
