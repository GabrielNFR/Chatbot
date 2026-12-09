package com.example.chatbot.controller;

import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.Conversa;
import com.example.chatbot.model.Mensagem;
import com.example.chatbot.model.enums.DesfechoOperacional;
import com.example.chatbot.model.enums.RemetenteMensagem;
import com.example.chatbot.model.enums.StatusConversa;
import com.example.chatbot.model.enums.StatusPesquisaSatisfacao;
import com.example.chatbot.repository.ClienteRepository;
import com.example.chatbot.repository.ConversaRepository;
import com.example.chatbot.repository.MensagemMemoriaRepository;
import com.example.chatbot.repository.MensagemRepository;
import com.example.chatbot.service.memoria.MemoriaConversaService;
import com.example.chatbot.service.memoria.SessaoInatividadeService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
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

/** US 03 — Continuidade de Conversação, Memória de Sessão (Spring AI + JPA) e Inatividade. */
@SpringBootTest
@AutoConfigureMockMvc
class ContinuidadeConversaEInatividadeTest {

    private static final AtomicLong CPF = new AtomicLong(80000000000L);

    @Autowired MockMvc api;
    @Autowired ClienteRepository clientes;
    @Autowired ConversaRepository conversas;
    @Autowired MensagemRepository mensagens;
    @Autowired MensagemMemoriaRepository memorias;
    @Autowired SessaoInatividadeService sessaoInatividade;
    @Autowired EntityManager entityManager;
    @Autowired TransactionTemplate transacao;

    @Test
    @DisplayName("mantem contexto em multiplos turnos com pronomes, troca de assunto e persistencia em JPA")
    void continuidadeComPronomesEMemoriaJpa() throws Exception {
        Long id = novaConversa();

        enviar(id, "Quais são os direitos do titular dos dados pela LGPD?");
        assertThat(ultimaResposta(id))
                .contains("LGPD")
                .contains("Fonte: Política de Privacidade e Proteção de Dados › Direitos do titular dos dados");

        // Confirma persistencia real da ChatMemory no Spring Data JPA
        assertThat(memorias.countByConversationId(MemoriaConversaService.chave(id))).isEqualTo(2);

        api.perform(get("/api/conversas/" + id + "/memoria"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversaId").value(id))
                .andExpect(jsonPath("$.statusConversa").value("ATIVA"))
                .andExpect(jsonPath("$.memoriaAtiva").value(true))
                .andExpect(jsonPath("$.ultimoDocumento").value("Política de Privacidade e Proteção de Dados"))
                .andExpect(jsonPath("$.ultimaSecao").value("Direitos do titular dos dados"))
                .andExpect(jsonPath("$.quantidadeMensagensNaMemoria").value(2))
                .andExpect(jsonPath("$.expiraPorInatividadeEm").isNotEmpty());

        // Turno 2 com pronome: deve permanecer em Privacidade (15 dias), nao pular para Chamados (2 dias)
        enviar(id, "E qual o prazo disso?");
        assertThat(ultimaResposta(id))
                .contains("15 dias")
                .contains("Fonte: Política de Privacidade e Proteção de Dados › Direitos do titular dos dados");

        // Turno 3: troca explicita de assunto para Chamados
        enviar(id, "Como abrir um chamado?");
        assertThat(ultimaResposta(id))
                .contains("Manual de Abertura e Acompanhamento de Chamados › Como abrir um chamado");

        // Turno 4 com pronome no novo assunto: agora 'prazo dele' responde sobre Chamados (2 dias uteis)
        enviar(id, "E qual o prazo dele?");
        assertThat(ultimaResposta(id))
                .contains("2 dias úteis")
                .contains("Fonte: Manual de Abertura e Acompanhamento de Chamados › Prazo de retorno dos chamados");

        // Turno 5 com outro pronome no mesmo assunto
        enviar(id, "Como cancelar ele?");
        assertThat(ultimaResposta(id))
                .contains("Fonte: Manual de Abertura e Acompanhamento de Chamados › Cancelar um chamado");

        // Turno 6 com referencia puramente anaforica ('Como faco isso?') resgata o topico ativo
        enviar(id, "Como faço isso?");
        assertThat(ultimaResposta(id))
                .contains("Fonte: Manual de Abertura e Acompanhamento de Chamados › Cancelar um chamado");

        // Turno 7 fora da base: memoria ativa nao induz alucinacao
        enviar(id, "Qual a previsão do tempo em Recife?");
        assertThat(ultimaResposta(id))
                .startsWith("Não encontrei essa informação nas diretrizes oficiais")
                .doesNotContain("Fonte:");
    }

    @Test
    @DisplayName("isola completamente a memoria de sessao entre conversas simultaneas")
    void isolaMemoriaEntreConversas() throws Exception {
        Long conversaLgpd = novaConversa();
        Long conversaChamado = novaConversa();

        enviar(conversaLgpd, "Quais são os direitos do titular pela LGPD?");
        enviar(conversaChamado, "Como abrir um chamado?");

        // Mesma mencao curta enviada nas duas conversas gera respostas distintas conforme cada sessao
        enviar(conversaLgpd, "Qual o prazo?");
        enviar(conversaChamado, "Qual o prazo?");

        assertThat(ultimaResposta(conversaLgpd))
                .contains("15 dias")
                .contains("Política de Privacidade");
        assertThat(ultimaResposta(conversaChamado))
                .contains("2 dias úteis")
                .contains("Manual de Abertura e Acompanhamento de Chamados");
    }

    @Test
    @DisplayName("encerramento manual limpa a ChatMemory preservando o historico de auditoria")
    void encerramentoManualLimpaChatMemory() throws Exception {
        Long id = novaConversa();
        enviar(id, "Como recuperar minha senha?");
        assertThat(memorias.countByConversationId(MemoriaConversaService.chave(id))).isEqualTo(2);

        api.perform(post("/api/conversas/" + id + "/encerrar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.desfechoOperacional").value("RESOLVIDO_ASSISTENTE"));

        assertThat(memorias.countByConversationId(MemoriaConversaService.chave(id))).isZero();
        assertThat(mensagens.findByConversaIdOrderByIdAsc(id)).hasSize(2);

        api.perform(get("/api/conversas/" + id + "/memoria"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusConversa").value("ENCERRADA"))
                .andExpect(jsonPath("$.memoriaAtiva").value(false))
                .andExpect(jsonPath("$.quantidadeMensagensNaMemoria").value(0))
                .andExpect(jsonPath("$.expiraPorInatividadeEm").isEmpty());
    }

    @Test
    @DisplayName("rotina automatica encerra apenas conversas ATIVA inativas, preserva fila humana e limpa memoria")
    void encerramentoAutomaticoPorInatividade() throws Exception {
        Long inativa = novaConversa();
        Long recente = novaConversa();
        Long naFilaHumana = novaConversa();

        enviar(inativa, "Como abrir um chamado?");
        enviar(recente, "Qual o horário de atendimento?");
        api.perform(post("/api/conversas/" + naFilaHumana + "/transferencia")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Preciso de um atendente\"}"))
                .andExpect(status().isOk());

        LocalDateTime agora = LocalDateTime.now();
        LocalDateTime ha45Minutos = agora.minusMinutes(45);
        definirUltimaInteracao(inativa, ha45Minutos);
        definirUltimaInteracao(naFilaHumana, ha45Minutos);

        int encerradas = sessaoInatividade.encerrarConversasInativas(agora);
        assertThat(encerradas).isEqualTo(1);

        Conversa convInativa = conversas.findById(inativa).orElseThrow();
        assertThat(convInativa.getStatus()).isEqualTo(StatusConversa.ENCERRADA);
        assertThat(convInativa.getDesfechoOperacional()).isEqualTo(DesfechoOperacional.NAO_RESOLVIDO);
        assertThat(convInativa.getStatusPesquisaSatisfacao()).isEqualTo(StatusPesquisaSatisfacao.PENDENTE);
        assertThat(convInativa.getEncerradaEm()).isNotNull();
        assertThat(memorias.countByConversationId(MemoriaConversaService.chave(inativa))).isZero();

        List<Mensagem> historicoInativa = mensagens.findByConversaIdOrderByIdAsc(inativa);
        assertThat(historicoInativa.getLast().getRemetente()).isEqualTo(RemetenteMensagem.SISTEMA);
        assertThat(historicoInativa.getLast().getConteudo())
                .isEqualTo(SessaoInatividadeService.MENSAGEM_ENCERRAMENTO_INATIVIDADE);

        Conversa convRecente = conversas.findById(recente).orElseThrow();
        assertThat(convRecente.getStatus()).isEqualTo(StatusConversa.ATIVA);
        assertThat(memorias.countByConversationId(MemoriaConversaService.chave(recente))).isEqualTo(2);

        Conversa convFila = conversas.findById(naFilaHumana).orElseThrow();
        assertThat(convFila.getStatus()).isEqualTo(StatusConversa.AGUARDANDO_ATENDIMENTO_HUMANO);
    }

    @Test
    @DisplayName("mensagem recebida apos inatividade efetiva o encerramento automatico e retorna 409 Conflict")
    void mensagemAposInatividadeEncerraImediatamenteSemRollback() throws Exception {
        Long id = novaConversa();
        enviar(id, "Como abrir um chamado?");
        assertThat(memorias.countByConversationId(MemoriaConversaService.chave(id))).isEqualTo(2);

        definirUltimaInteracao(id, LocalDateTime.now().minusMinutes(35));

        api.perform(post("/api/conversas/" + id + "/mensagens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conteudo\":\"E qual o prazo dele?\"}"))
                .andExpect(status().isConflict());

        // Confirma que o encerramento automatico foi COMMITADO mesmo com o HTTP 409
        Conversa conversa = conversas.findById(id).orElseThrow();
        assertThat(conversa.getStatus()).isEqualTo(StatusConversa.ENCERRADA);
        assertThat(conversa.getDesfechoOperacional()).isEqualTo(DesfechoOperacional.NAO_RESOLVIDO);
        assertThat(conversa.getStatusPesquisaSatisfacao()).isEqualTo(StatusPesquisaSatisfacao.PENDENTE);
        assertThat(memorias.countByConversationId(MemoriaConversaService.chave(id))).isZero();

        List<Mensagem> historico = mensagens.findByConversaIdOrderByIdAsc(id);
        assertThat(historico).extracting(Mensagem::getRemetente)
                .containsExactly(RemetenteMensagem.CLIENTE, RemetenteMensagem.CHATBOT, RemetenteMensagem.SISTEMA);
        assertThat(historico.getLast().getConteudo())
                .isEqualTo(SessaoInatividadeService.MENSAGEM_ENCERRAMENTO_INATIVIDADE);
    }

    @Test
    @DisplayName("GET /api/conversas/{id}/memoria retorna 404 para conversa inexistente")
    void memoriaDeConversaInexistenteRetorna404() throws Exception {
        api.perform(get("/api/conversas/999999/memoria"))
                .andExpect(status().isNotFound());
    }

    private void enviar(Long conversaId, String texto) throws Exception {
        api.perform(post("/api/conversas/" + conversaId + "/mensagens")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conteudo\":\"" + texto + "\"}"))
                .andExpect(status().isCreated());
    }

    private String ultimaResposta(Long conversaId) {
        List<Mensagem> historico = mensagens.findByConversaIdOrderByIdAsc(conversaId);
        Mensagem ultima = historico.getLast();
        assertThat(ultima.getRemetente()).isEqualTo(RemetenteMensagem.CHATBOT);
        return ultima.getConteudo();
    }

    private Long novaConversa() {
        return transacao.execute(status -> {
            String cpf = String.valueOf(CPF.incrementAndGet());
            Cliente cliente = clientes.save(new Cliente("Usuaria US03", cpf, cpf + "@exemplo.com", null));
            return conversas.save(cliente.iniciarConversa("WEB")).getId();
        });
    }

    private void definirUltimaInteracao(Long conversaId, LocalDateTime instante) {
        transacao.executeWithoutResult(status -> entityManager
                .createQuery("update Conversa c set c.ultimaInteracaoEm = :instante where c.id = :id")
                .setParameter("instante", instante)
                .setParameter("id", conversaId)
                .executeUpdate());
    }
}
