package com.example.chatbot.service.conhecimento;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Gera a resposta do assistente a uma pergunta em texto livre (US 02).
 *
 * <p>Regras da US 02 garantidas aqui:
 * <ul>
 *   <li>a resposta vem <strong>somente</strong> dos documentos oficiais ativos;</li>
 *   <li>sem correspondência na base, o assistente declara isso e não especula;</li>
 *   <li>a resposta é concisa e cita a fonte.</li>
 * </ul>
 *
 * <p>Hoje a redação é <em>extrativa</em>: devolve o trecho oficial mais
 * relevante. Na integração com o LLM (Spring AI), apenas
 * {@link #redigirResposta} muda: os mesmos trechos recuperados passam a ser o
 * contexto do prompt, e as respostas de orientação/fora da base continuam
 * determinísticas, sem chamar o modelo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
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

    /** Nunca lança exceção: falhas viram uma mensagem amigável de contingência. */
    public String responder(String pergunta) {
        if (!IndiceBaseConhecimento.possuiTermosDeBusca(pergunta)) {
            return RESPOSTA_SEM_PERGUNTA;
        }
        try {
            List<TrechoRelevante> trechos = baseConhecimento.buscar(pergunta);
            if (trechos.isEmpty()) {
                return RESPOSTA_FORA_DA_BASE;
            }
            return redigirResposta(trechos);
        } catch (RuntimeException e) {
            log.warn("Falha ao consultar a base de diretrizes oficiais.", e);
            return RESPOSTA_INDISPONIVEL;
        }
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
