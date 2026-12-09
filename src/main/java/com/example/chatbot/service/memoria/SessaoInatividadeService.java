package com.example.chatbot.service.memoria;

import com.example.chatbot.model.Conversa;
import com.example.chatbot.model.Mensagem;
import com.example.chatbot.model.enums.StatusConversa;
import com.example.chatbot.repository.ConversaRepository;
import com.example.chatbot.repository.MensagemRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Controla o encerramento automático de conversas ativas após período de
 * inatividade e a limpeza correspondente da {@code ChatMemory} (US 03).
 *
 * <p>Atua em duas frentes complementares:
 * <ul>
 *   <li>verificação periódica agendada ({@link #verificarInatividadeAgendada});</li>
 *   <li>verificação imediata sob demanda ao receber nova mensagem ({@link #encerrarSeInativa}).</li>
 * </ul>
 *
 * <p>Somente conversas com status {@link StatusConversa#ATIVA} (conduzidas pelo
 * assistente) são encerradas automaticamente por inatividade, preservando
 * conversas na fila ou em atendimento humano (US 07).
 */
@Slf4j
@Service
public class SessaoInatividadeService {

    public static final String MENSAGEM_ENCERRAMENTO_INATIVIDADE =
            "Esta conversa foi encerrada automaticamente por inatividade. "
                    + "Caso ainda precise de ajuda, inicie uma nova conversa.";

    private final ConversaRepository conversas;
    private final MensagemRepository mensagens;
    private final MemoriaConversaService memoriaConversa;
    private final TransactionTemplate transacao;
    private final Duration tempoMaximoInatividade;
    private final boolean encerramentoAutomaticoAtivo;

    public SessaoInatividadeService(
            ConversaRepository conversas,
            MensagemRepository mensagens,
            MemoriaConversaService memoriaConversa,
            TransactionTemplate transacao,
            @Value("${app.sessao.inatividade-minutos:30}") long inatividadeMinutos,
            @Value("${app.sessao.encerramento-automatico.ativo:true}") boolean encerramentoAutomaticoAtivo) {
        if (inatividadeMinutos < 1) {
            throw new IllegalArgumentException("app.sessao.inatividade-minutos deve ser ao menos 1.");
        }
        this.conversas = conversas;
        this.mensagens = mensagens;
        this.memoriaConversa = memoriaConversa;
        this.transacao = transacao;
        this.tempoMaximoInatividade = Duration.ofMinutes(inatividadeMinutos);
        this.encerramentoAutomaticoAtivo = encerramentoAutomaticoAtivo;
    }

    @Scheduled(fixedDelayString = "${app.sessao.verificacao-intervalo-ms:60000}")
    public void verificarInatividadeAgendada() {
        if (!encerramentoAutomaticoAtivo) {
            return;
        }
        encerrarConversasInativas(LocalDateTime.now());
    }

    public int encerrarConversasInativas() {
        return encerrarConversasInativas(LocalDateTime.now());
    }

    /**
     * Localiza e encerra todas as conversas {@code ATIVA} cuja última interação
     * ultrapassou o limite de inatividade em relação a {@code referencia}.
     */
    public int encerrarConversasInativas(LocalDateTime referencia) {
        LocalDateTime limite = referencia.minus(tempoMaximoInatividade);
        List<Long> candidatas = conversas.buscarIdsInativas(StatusConversa.ATIVA, limite);
        int encerradas = 0;

        for (Long conversaId : candidatas) {
            boolean encerrada = Boolean.TRUE.equals(transacao.execute(status ->
                    conversas.buscarParaAtualizar(conversaId)
                            .map(conversa -> encerrarSeInativa(conversa, referencia))
                            .orElse(false)));
            if (encerrada) {
                encerradas++;
            }
        }

        if (encerradas > 0) {
            log.info("Encerradas {} conversa(s) automaticamente por inatividade (limite: {} min).",
                    encerradas, tempoMaximoInatividade.toMinutes());
        }
        return encerradas;
    }

    /**
     * Verifica e encerra uma conversa ativa já bloqueada para atualização caso
     * o limite de inatividade tenha sido excedido, limpando sua memória de sessão.
     */
    public boolean encerrarSeInativa(Conversa conversa, LocalDateTime referencia) {
        if (conversa == null || !conversa.estaAtiva()) {
            return false;
        }
        Optional<Mensagem> aviso = conversa.encerrarPorInatividadeSeExcedida(
                tempoMaximoInatividade,
                referencia,
                MENSAGEM_ENCERRAMENTO_INATIVIDADE);
        if (!conversa.encerrada()) {
            return false;
        }
        aviso.ifPresent(mensagens::save);
        memoriaConversa.limpar(conversa.getId());
        return true;
    }

    public Duration getTempoMaximoInatividade() {
        return tempoMaximoInatividade;
    }
}
