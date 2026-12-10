package com.example.chatbot.service.conhecimento;

import com.example.chatbot.model.PersonaAssistente;
import com.example.chatbot.service.PersonaAssistenteService;
import com.example.chatbot.service.memoria.ContextoConversa;
import com.example.chatbot.service.memoria.MemoriaConversaService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Gera a resposta do assistente a uma pergunta em texto livre (US 02) com
 * continuidade conversacional apoiada na {@code ChatMemory} do Spring AI (US 03).
 *
 * <p>Regras garantidas aqui:
 * <ul>
 *   <li>a resposta vem <strong>somente</strong> dos documentos oficiais ativos (US 02);</li>
 *   <li>sem correspondência na base, o assistente declara isso e não especula (US 02);</li>
 *   <li>a resposta é concisa e cita a fonte (US 02);</li>
 *   <li>pronomes e menções curtas resgatam o contexto imediato da sessão sem
 *       misturar conversas diferentes (US 03).</li>
 * </ul>
 *
 * <p>Hoje a redação é <em>extrativa</em>: devolve o trecho oficial mais
 * relevante. Na integração com o LLM (Spring AI), apenas
 * {@link #redigirResposta} muda: os mesmos trechos recuperados e o histórico da
 * {@code ChatMemory} passam a compor o contexto do prompt, e as respostas de
 * orientação/fora da base continuam determinísticas, sem chamar o modelo.
 */
@Slf4j
@Service
public class AssistenteService {

    static final String RESPOSTA_SEM_PERGUNTA =
            "Pode me contar qual é a sua dúvida? Eu respondo com base nas diretrizes oficiais do Portal de Serviços.";

    static final String RESPOSTA_FORA_DA_BASE =
            "Não encontrei essa informação nas diretrizes oficiais e, para não passar uma orientação "
                    + "incorreta, prefiro não supor.\n\n"
                    + "Você pode reformular a pergunta com outras palavras ou solicitar atendimento humano.";

    static final String RESPOSTA_INDISPONIVEL =
            "No momento não consegui consultar as diretrizes oficiais. "
                    + "Tente novamente em instantes ou solicite atendimento humano.";

    private static final int TAMANHO_MAXIMO_RESPOSTA = 900;

    private final BaseConhecimentoService baseConhecimento;
    private final MemoriaConversaService memoriaConversa;
    private final PersonaAssistenteService persona;
    private final RedatorResposta redator;

    @Autowired
    public AssistenteService(
            BaseConhecimentoService baseConhecimento,
            MemoriaConversaService memoriaConversa,
            PersonaAssistenteService persona,
            RedatorResposta redator) {
        this.baseConhecimento = baseConhecimento;
        this.memoriaConversa = memoriaConversa;
        this.persona = persona;
        this.redator = redator;
    }

    AssistenteService(BaseConhecimentoService baseConhecimento) {
        this(baseConhecimento, null, null, null);
    }

    /** Nunca lança exceção: falhas viram uma mensagem amigável de contingência. */
    public String responder(String pergunta) {
        return responder(null, pergunta);
    }

    /**
     * Responde a uma pergunta dentro de uma sessão de conversa, consultando e
     * atualizando a memória de sessão ({@code ChatMemory}) persistida em JPA.
     */
    public String responder(Long conversaId, String pergunta) {
        ContextoConversa contexto = carregarContexto(conversaId);
        boolean temTermos = IndiceBaseConhecimento.possuiTermosDeBusca(pergunta);
        boolean continuacaoContextual = !temTermos
                && IndiceBaseConhecimento.possuiReferenciaContextual(pergunta)
                && contexto.possuiContexto();

        if (!temTermos && !continuacaoContextual) {
            return RESPOSTA_SEM_PERGUNTA;
        }
        try {
            List<TrechoRelevante> trechos = contexto.possuiContexto()
                    ? baseConhecimento.buscar(pergunta, contexto)
                    : baseConhecimento.buscar(pergunta);
            if (trechos.isEmpty()) {
                registrarNaMemoria(conversaId, pergunta, RESPOSTA_FORA_DA_BASE, null);
                return RESPOSTA_FORA_DA_BASE;
            }
            TrechoRelevante principal = trechos.getFirst();
            String resposta = redigir(pergunta, trechos, contexto);
            registrarNaMemoria(conversaId, pergunta, resposta, principal);
            return resposta;
        } catch (RuntimeException e) {
            log.warn("Falha ao consultar a base de diretrizes oficiais.", e);
            return RESPOSTA_INDISPONIVEL;
        }
    }

    private ContextoConversa carregarContexto(Long conversaId) {
        if (conversaId == null || memoriaConversa == null) {
            return ContextoConversa.vazio();
        }
        try {
            return memoriaConversa.obterContexto(conversaId);
        } catch (RuntimeException e) {
            log.warn("Falha ao carregar memoria de sessao da conversa {}.", conversaId, e);
            return ContextoConversa.vazio();
        }
    }

    private void registrarNaMemoria(
            Long conversaId,
            String pergunta,
            String resposta,
            TrechoRelevante trechoPrincipal) {
        if (conversaId == null || memoriaConversa == null || pergunta == null || pergunta.isBlank()) {
            return;
        }
        try {
            memoriaConversa.registrarInteracao(conversaId, pergunta, resposta, trechoPrincipal);
        } catch (RuntimeException e) {
            log.warn("Falha ao persistir memoria de sessao da conversa {}.", conversaId, e);
        }
    }

    /**
     * US 09: prefere a redacao do modelo de linguagem, com a persona vigente e
     * os trechos oficiais como contexto. Sem modelo configurado, com resposta
     * vazia ou falha na chamada, mantem a redacao extrativa da US 02.
     */
    private String redigir(
            String pergunta,
            List<TrechoRelevante> trechos,
            ContextoConversa contexto) {

        if (redator != null && redator.disponivel()) {
            String systemPrompt = persona != null
                    ? persona.obter().comoSystemPrompt()
                    : PersonaAssistente.padrao().comoSystemPrompt();

            var gerada = redator.redigir(systemPrompt, pergunta, trechos, contexto);

            if (gerada.isPresent()) {
                return gerada.get();
            }

            log.warn("Modelo nao respondeu; usando a redacao extrativa.");
        }

        return redigirResposta(trechos);
    }

    private String redigirResposta(List<TrechoRelevante> trechos) {
        TrechoRelevante principal = trechos.getFirst();
        return "Segundo as diretrizes oficiais:\n\n"
                + resumir(principal.conteudo())
                + "\n\nFonte: " + principal.fonte();
    }

    /** Mantém a resposta curta cortando em fim de parágrafo, nunca no meio de uma frase. */
    private static String resumir(String conteudo) {
        if (conteudo.length() <= TAMANHO_MAXIMO_RESPOSTA) {
            return conteudo;
        }
        StringBuilder resumo = new StringBuilder();
        for (String paragrafo : conteudo.split("\\n\\s*\\n")) {
            if (!resumo.isEmpty() && resumo.length() + paragrafo.length() + 2 > TAMANHO_MAXIMO_RESPOSTA) {
                break;
            }
            if (!resumo.isEmpty()) {
                resumo.append("\n\n");
            }
            resumo.append(paragrafo.strip());
        }
        return resumo.toString();
    }
}
