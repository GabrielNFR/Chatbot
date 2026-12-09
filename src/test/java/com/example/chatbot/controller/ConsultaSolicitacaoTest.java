package com.example.chatbot.controller;

import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.Mensagem;
import com.example.chatbot.model.Solicitacao;
import com.example.chatbot.model.enums.RemetenteMensagem;
import com.example.chatbot.model.enums.StatusSolicitacao;
import com.example.chatbot.repository.ClienteRepository;
import com.example.chatbot.repository.ConversaRepository;
import com.example.chatbot.repository.MensagemRepository;
import com.example.chatbot.repository.MensagemMemoriaRepository;
import com.example.chatbot.repository.SolicitacaoRepository;
import com.example.chatbot.service.memoria.MemoriaConversaService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ConsultaSolicitacaoTest {

    private static final AtomicLong CPF =
            new AtomicLong(90000000000L);

    private static final AtomicLong PROTOCOLO =
            new AtomicLong(50000L);

    @Autowired MockMvc api;
    @Autowired ClienteRepository clientes;
    @Autowired ConversaRepository conversas;
    @Autowired MensagemRepository mensagens;
    @Autowired SolicitacaoRepository solicitacoes;
    @Autowired MensagemMemoriaRepository memorias;
    @Autowired MemoriaConversaService memoriaConversa;
    @Autowired TransactionTemplate transacao;

    @Test
    void consultaProtocoloDoProprioCliente() throws Exception {
        Long id = novaConversa();

        String protocolo = criarSolicitacao(
                id, StatusSolicitacao.EM_ANDAMENTO);

        enviar(id, "Qual o status do protocolo " + protocolo + "?");

        assertThat(ultimaResposta(id))
                .contains("Protocolo: " + protocolo)
                .contains("Descrição: Solicitação de teste")
                .contains("Status: Em andamento")
                .contains("Aberto em:")
                .contains("Última atualização:")
                .contains("Prazo previsto: 20/12/2026 14:00");
    }

    @Test
    void naoPermiteConsultarProtocoloDeOutroCliente() throws Exception {
        Long conversaA = novaConversa();
        Long conversaB = novaConversa();

        String protocolo = criarSolicitacao(
                conversaB, StatusSolicitacao.ABERTA);

        enviar(conversaA,
                "Qual o status do protocolo " + protocolo + "?");

        assertThat(ultimaResposta(conversaA))
                .contains("Não encontrei esse protocolo")
                .doesNotContain("Descrição:")
                .doesNotContain("Status:")
                .doesNotContain("Prazo previsto:");
    }

    @Test
    void informaQuandoProtocoloNaoExiste() throws Exception {
        Long id = novaConversa();

        enviar(id, "Qual o status do protocolo 999999999?");

        assertThat(ultimaResposta(id))
                .contains("Não encontrei esse protocolo");
    }

    @Test
    void listaSomenteSolicitacoesDoProprioCliente() throws Exception {
        Long conversaA = novaConversa();
        Long conversaB = novaConversa();

        String protocoloA = criarSolicitacao(
                conversaA, StatusSolicitacao.ABERTA);

        String protocoloB = criarSolicitacao(
                conversaA, StatusSolicitacao.RESOLVIDA);

        String protocoloOutroCliente = criarSolicitacao(
                conversaB, StatusSolicitacao.ABERTA);

        enviar(conversaA, "Quais são minhas solicitações?");

        assertThat(ultimaResposta(conversaA))
                .contains("Protocolo: " + protocoloA)
                .contains("Protocolo: " + protocoloB)
                .doesNotContain("Protocolo: " + protocoloOutroCliente);
    }

    @Test
    void listaSomenteSolicitacoesPendentes() throws Exception {
        Long id = novaConversa();

        String aberta = criarSolicitacao(
                id, StatusSolicitacao.ABERTA);

        String emAnalise = criarSolicitacao(
                id, StatusSolicitacao.EM_ANALISE);

        String emAndamento = criarSolicitacao(
                id, StatusSolicitacao.EM_ANDAMENTO);

        String resolvida = criarSolicitacao(
                id, StatusSolicitacao.RESOLVIDA);

        String cancelada = criarSolicitacao(
                id, StatusSolicitacao.CANCELADA);

        enviar(id, "Tenho solicitações pendentes?");

        assertThat(ultimaResposta(id))
                .contains("Protocolo: " + aberta)
                .contains("Protocolo: " + emAnalise)
                .contains("Protocolo: " + emAndamento)
                .doesNotContain("Protocolo: " + resolvida)
                .doesNotContain("Protocolo: " + cancelada);
    }

    @Test
    void orientaClienteSemSolicitacoesPendentes() throws Exception {
        Long id = novaConversa();

        criarSolicitacao(id, StatusSolicitacao.RESOLVIDA);

        enviar(id, "Tenho solicitações pendentes?");

        assertThat(ultimaResposta(id))
                .contains("Você não possui solicitações pendentes")
                .contains("abertura de um novo protocolo");
    }

    @Test
    void informaQuandoClienteNaoPossuiSolicitacoes() throws Exception {
        Long id = novaConversa();

        enviar(id, "Quais são minhas solicitações?");

        assertThat(ultimaResposta(id))
                .contains("Não encontrei solicitações vinculadas")
                .contains("abertura de um protocolo");
    }

    @Test
    void registraConsultaNaMemoriaDeSessao() throws Exception {
        Long id = novaConversa();

        String protocolo = criarSolicitacao(
                id, StatusSolicitacao.EM_ANALISE);

        String pergunta =
                "Qual o status do protocolo " + protocolo + "?";

        enviar(id, pergunta);

        assertThat(memorias.countByConversationId(
                MemoriaConversaService.chave(id)))
                .isEqualTo(2);

        var historico = memoriaConversa.obterHistorico(id);

        assertThat(historico).hasSize(2);
        assertThat(historico.getFirst().getText())
                .isEqualTo(pergunta);
        assertThat(historico.getLast().getText())
                .isEqualTo(ultimaResposta(id));

        api.perform(get("/api/conversas/" + id + "/memoria"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(
                        "$.quantidadeMensagensNaMemoria").value(2));
    }

    @Test
    void preservaRespostaDaBaseOficial() throws Exception {
        Long id = novaConversa();

        enviar(id, "Qual o horário de atendimento?");

        assertThat(ultimaResposta(id))
                .contains("das 8h às 18h")
                .contains("Fonte: Diretrizes de Atendimento ao Cliente");
    }

    @Test
    void naoRespondeConsultaNaFilaDeAtendimentoHumano()
            throws Exception {

        Long id = novaConversa();

        String protocolo = criarSolicitacao(
                id, StatusSolicitacao.ABERTA);

        api.perform(post("/api/conversas/" + id + "/transferencia")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Preciso de um atendente\"}"))
                .andExpect(status().isOk());

        enviar(id, "Qual o status do protocolo " + protocolo + "?");

        assertThat(mensagens.findByConversaIdOrderByIdAsc(id))
                .extracting(Mensagem::getRemetente)
                .containsExactly(
                        RemetenteMensagem.SISTEMA,
                        RemetenteMensagem.CLIENTE);

        assertThat(memorias.countByConversationId(
                MemoriaConversaService.chave(id)))
                .isZero();
    }

    @Test
    void recuperaProtocoloEmPerguntaContextual() throws Exception {
        Long id = novaConversa();

        String protocolo = criarSolicitacao(
                id, StatusSolicitacao.EM_ANDAMENTO);

        enviar(id, "Qual o status do protocolo " + protocolo + "?");

        enviar(id, "E qual é o prazo dele?");

        assertThat(ultimaResposta(id))
                .contains("Protocolo: " + protocolo)
                .contains("Status: Em andamento")
                .contains("Prazo previsto: 20/12/2026 14:00");

        assertThat(memorias.countByConversationId(
                MemoriaConversaService.chave(id)))
                .isEqualTo(4);
        }

    @Test
void consultaStatusAtualizadoEmPerguntaContextual()
        throws Exception {

    Long id = novaConversa();

    String protocolo = criarSolicitacao(
            id, StatusSolicitacao.ABERTA);

    enviar(id, "Qual o status do protocolo " + protocolo + "?");

    assertThat(ultimaResposta(id))
            .contains("Status: Aberta");

    transacao.executeWithoutResult(status -> {

        Long clienteId = conversas.findById(id)
                .orElseThrow()
                .getCliente()
                .getId();

        Solicitacao solicitacao = solicitacoes
                .findByProtocoloAndClienteId(protocolo, clienteId)
                .orElseThrow();

        solicitacao.atualizarStatus(
                StatusSolicitacao.EM_ANDAMENTO);
    });

    enviar(id, "Qual o status?");

    assertThat(ultimaResposta(id))
            .contains("Protocolo: " + protocolo)
            .contains("Status: Em andamento")
            .doesNotContain("Status: Aberta");
}

    @Test
void isolaProtocolosEntreConversas() throws Exception {
    Long conversaA = novaConversa();
    Long conversaB = novaConversa();

    String protocoloA = criarSolicitacao(
            conversaA, StatusSolicitacao.EM_ANALISE);

    String protocoloB = criarSolicitacao(
            conversaB, StatusSolicitacao.EM_ANDAMENTO);

    enviar(conversaA,
            "Qual o status do protocolo " + protocoloA + "?");

    enviar(conversaB,
            "Qual o status do protocolo " + protocoloB + "?");

    enviar(conversaA, "Qual o prazo?");
    enviar(conversaB, "Qual o prazo?");

    assertThat(ultimaResposta(conversaA))
            .contains("Protocolo: " + protocoloA)
            .doesNotContain("Protocolo: " + protocoloB);

    assertThat(ultimaResposta(conversaB))
            .contains("Protocolo: " + protocoloB)
            .doesNotContain("Protocolo: " + protocoloA);
}

    @Test
void naoRecuperaProtocoloAposMudancaDeAssunto()
        throws Exception {

    Long id = novaConversa();

    String protocolo = criarSolicitacao(
            id, StatusSolicitacao.ABERTA);

    enviar(id, "Qual o status do protocolo " + protocolo + "?");

    enviar(id, "Quais são os direitos do titular dos dados pela LGPD?");

    assertThat(ultimaResposta(id))
            .contains("Política de Privacidade");

    enviar(id, "E qual o prazo disso?");

    assertThat(ultimaResposta(id))
            .contains("15 dias")
            .contains("Política de Privacidade")
            .doesNotContain("Protocolo: " + protocolo);
}
  
    @Test
void naoRecuperaProtocoloAnteriorAposConsultaInvalida()
        throws Exception {

    Long id = novaConversa();

    String protocolo = criarSolicitacao(
            id, StatusSolicitacao.ABERTA);

    enviar(id, "Qual o status do protocolo " + protocolo + "?");

    enviar(id, "Qual o status do protocolo 999999999?");

    assertThat(ultimaResposta(id))
            .contains("Não encontrei esse protocolo");

    enviar(id, "Qual o prazo?");

    assertThat(ultimaResposta(id))
            .doesNotContain("Protocolo: " + protocolo);
}

   @Test
void reconheceSolicitacoesEmAberto() throws Exception {

    Long id = novaConversa();

    String protocoloPendente = criarSolicitacao(
            id, StatusSolicitacao.EM_ANALISE);

    String protocoloResolvido = criarSolicitacao(
            id, StatusSolicitacao.RESOLVIDA);

    enviar(id, "Existem solicitações em aberto?");

    assertThat(ultimaResposta(id))
            .contains("Estas são suas solicitações pendentes:")
            .contains("Protocolo: " + protocoloPendente)
            .doesNotContain("Protocolo: " + protocoloResolvido);
}

    @Test
void naoInterceptaPerguntaGenericaSobreChamados()
        throws Exception {

    Long id = novaConversa();

    enviar(id, "Qual o prazo para abrir um chamado?");

    assertThat(ultimaResposta(id))
            .contains("Fonte:")
            .doesNotContain("Informe o número do protocolo")
            .doesNotContain("Protocolo:");
}

    @Test
void orientaClienteQuandoNaoInformaProtocolo()
        throws Exception {

    Long id = novaConversa();

    enviar(id, "Qual o status do meu protocolo?");

    assertThat(ultimaResposta(id))
            .contains("Informe o número do protocolo")
            .contains("solicitações pendentes");
}

    private void enviar(Long conversaId, String texto)
            throws Exception {

        api.perform(post("/api/conversas/" + conversaId + "/mensagens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conteudo\":\"" + texto + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.remetente").value("CLIENTE"))
                .andExpect(jsonPath("$.conteudo").value(texto));
    }

    private String ultimaResposta(Long conversaId) {
        List<Mensagem> historico =
                mensagens.findByConversaIdOrderByIdAsc(conversaId);

        Mensagem ultima = historico.getLast();

        assertThat(ultima.getRemetente())
                .isEqualTo(RemetenteMensagem.CHATBOT);

        return ultima.getConteudo();
    }

    private Long novaConversa() {
        return transacao.execute(status -> {
            String cpf = String.valueOf(CPF.incrementAndGet());

            Cliente cliente = clientes.save(new Cliente(
                    "Cliente US05",
                    cpf,
                    cpf + "@exemplo.com",
                    null));

            return conversas.save(
                    cliente.iniciarConversa("WEB")).getId();
        });
    }

    private String criarSolicitacao(
            Long conversaId,
            StatusSolicitacao statusSolicitacao) {

        return transacao.execute(status -> {
            Cliente cliente = conversas.findById(conversaId)
                    .orElseThrow()
                    .getCliente();

            String protocolo =
                    String.valueOf(PROTOCOLO.incrementAndGet());

            Solicitacao solicitacao = new Solicitacao(
                    protocolo,
                    cliente,
                    "Solicitação de teste",
                    LocalDateTime.of(2026, 12, 20, 14, 0));

            solicitacao.atualizarStatus(statusSolicitacao);

            solicitacoes.save(solicitacao);

            return protocolo;
        });
    }
}