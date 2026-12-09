package com.example.chatbot.service.conhecimento;

import com.example.chatbot.model.DocumentoOficial;
import com.example.chatbot.service.memoria.ContextoConversa;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Índice em memória dos documentos oficiais, dividido em trechos (uma seção
 * {@code ##} de Markdown por trecho) e consultado por BM25.
 *
 * <p>É a etapa de <em>recuperação</em> do RAG: decide quais trechos da base
 * homologada respondem à pergunta. Quando o LLM for integrado, esses mesmos
 * trechos viram o contexto enviado ao modelo.
 *
 * <p>Um trecho só é considerado relevante se contiver ao menos a fração
 * {@code coberturaMinima} dos termos da pergunta. Isso evita que uma única
 * palavra em comum ("horário do jogo") puxe um trecho fora de contexto.
 */
public final class IndiceBaseConhecimento {

    private static final double K1 = 1.2;
    private static final double B = 0.75;
    private static final int PESO_TITULO_SECAO = 2;
    private static final double BONUS_DOCUMENTO_FORTE = 2.5;
    private static final double BONUS_SECAO_FORTE = 1.3;
    private static final double BONUS_DOCUMENTO_SUAVE = 1.25;
    private static final double BONUS_SECAO_SUAVE = 1.12;
    private static final int LIMITE_TERMOS_MENCAO_CURTA = 3;

    private record Trecho(
            Long documentoId,
            String documento,
            String secao,
            String conteudo,
            Map<String, Integer> frequencias,
            int tamanho) {
    }

    private final List<Trecho> trechos;
    private final Map<String, Integer> trechosPorTermo;
    private final double tamanhoMedio;

    private IndiceBaseConhecimento(List<Trecho> trechos) {
        this.trechos = trechos;
        this.trechosPorTermo = new HashMap<>();
        for (Trecho trecho : trechos) {
            trecho.frequencias().keySet().forEach(termo -> trechosPorTermo.merge(termo, 1, Integer::sum));
        }
        this.tamanhoMedio = trechos.stream().mapToInt(Trecho::tamanho).average().orElse(1);
    }

    public static IndiceBaseConhecimento construir(List<DocumentoOficial> documentos) {
        List<Trecho> trechos = new ArrayList<>();
        for (DocumentoOficial documento : documentos) {
            if (!documento.estaAtivo()) {
                continue;
            }
            for (Secao secao : dividirEmSecoes(documento.getConteudo())) {
                trechos.add(indexar(documento, secao));
            }
        }
        return new IndiceBaseConhecimento(trechos);
    }

    /** {@code false} quando a mensagem só tem saudações/palavras vazias (ex.: "oi", "bom dia"). */
    public static boolean possuiTermosDeBusca(String pergunta) {
        return !TextoPortugues.termos(pergunta).isEmpty();
    }

    /** {@code true} quando a mensagem usa pronomes ou conectivos de continuação da sessão (US 03). */
    public static boolean possuiReferenciaContextual(String pergunta) {
        return TextoPortugues.possuiReferenciaContextual(pergunta);
    }

    public List<TrechoRelevante> buscar(String pergunta, double coberturaMinima, int limite) {
        return buscarComContexto(pergunta, ContextoConversa.vazio(), coberturaMinima, limite);
    }

    /**
     * Busca trechos oficiais levando em conta o contexto imediato da sessão
     * (US 03): desambigua pronomes e menções curtas em favor do assunto ativo
     * sem violar a cobertura mínima da pergunta atual (US 02).
     */
    public List<TrechoRelevante> buscarComContexto(
            String pergunta,
            ContextoConversa contexto,
            double coberturaMinima,
            int limite) {
        if (trechos.isEmpty()) {
            return List.of();
        }

        ContextoConversa contextoEfetivo = contexto == null ? ContextoConversa.vazio() : contexto;
        Set<String> consulta = new LinkedHashSet<>(TextoPortugues.termos(pergunta));
        boolean referenciaContextual = TextoPortugues.possuiReferenciaContextual(pergunta);

        if (consulta.isEmpty()) {
            if (referenciaContextual && contextoEfetivo.possuiContexto()) {
                return resgatarTrechoDoContexto(contextoEfetivo, coberturaMinima, limite);
            }
            return List.of();
        }

        int total = trechos.size();
        List<TrechoRelevante> encontrados = new ArrayList<>();

        for (Trecho trecho : trechos) {
            double pontuacao = 0;
            int termosEncontrados = 0;
            for (String termo : consulta) {
                Integer frequencia = trecho.frequencias().get(termo);
                if (frequencia == null) {
                    continue;
                }
                termosEncontrados++;
                int comTermo = trechosPorTermo.get(termo);
                double idf = Math.log(1 + (total - comTermo + 0.5) / (comTermo + 0.5));
                double normalizacao = K1 * (1 - B + B * trecho.tamanho() / tamanhoMedio);
                pontuacao += idf * frequencia * (K1 + 1) / (frequencia + normalizacao);
            }

            double cobertura = (double) termosEncontrados / consulta.size();
            if (pontuacao > 0 && cobertura >= coberturaMinima) {
                double fator = fatorContextual(trecho, contextoEfetivo, referenciaContextual, consulta.size());
                double pontuacaoFinal = fator > 1.0
                        ? pontuacao * (0.5 + 0.5 * cobertura) * fator
                        : pontuacao;
                encontrados.add(new TrechoRelevante(
                        trecho.documentoId(), trecho.documento(), trecho.secao(), trecho.conteudo(), pontuacaoFinal));
            }
        }

        return encontrados.stream()
                .sorted(Comparator.comparingDouble(TrechoRelevante::pontuacao).reversed())
                .limit(Math.max(limite, 1))
                .toList();
    }

    private List<TrechoRelevante> resgatarTrechoDoContexto(
            ContextoConversa contexto,
            double coberturaMinima,
            int limite) {
        if (contexto.possuiAssuntoAtivo()) {
            for (Trecho trecho : trechos) {
                if (mesmoTexto(trecho.documento(), contexto.ultimoDocumento())
                        && Objects.equals(normalizarOpcional(trecho.secao()), normalizarOpcional(contexto.ultimaSecao()))) {
                    return List.of(new TrechoRelevante(
                            trecho.documentoId(), trecho.documento(), trecho.secao(), trecho.conteudo(), 1.0));
                }
            }
        }
        if (contexto.ultimaPergunta() != null && !contexto.ultimaPergunta().isBlank()) {
            return buscar(contexto.ultimaPergunta(), coberturaMinima, limite);
        }
        return List.of();
    }

    private static double fatorContextual(
            Trecho trecho,
            ContextoConversa contexto,
            boolean referenciaContextual,
            int quantidadeTermos) {
        if (!contexto.possuiAssuntoAtivo()) {
            return 1.0;
        }
        if (!mesmoTexto(trecho.documento(), contexto.ultimoDocumento())) {
            return 1.0;
        }
        boolean mesmaSecao = Objects.equals(
                normalizarOpcional(trecho.secao()),
                normalizarOpcional(contexto.ultimaSecao()));

        if (referenciaContextual || quantidadeTermos == 1) {
            return mesmaSecao ? BONUS_DOCUMENTO_FORTE * BONUS_SECAO_FORTE : BONUS_DOCUMENTO_FORTE;
        }
        if (quantidadeTermos <= LIMITE_TERMOS_MENCAO_CURTA) {
            return mesmaSecao ? BONUS_DOCUMENTO_SUAVE * BONUS_SECAO_SUAVE : BONUS_DOCUMENTO_SUAVE;
        }
        return 1.0;
    }

    private static boolean mesmoTexto(String a, String b) {
        return Objects.equals(normalizarOpcional(a), normalizarOpcional(b));
    }

    private static String normalizarOpcional(String valor) {
        return valor == null ? null : TextoPortugues.normalizar(valor).strip();
    }

    private static Trecho indexar(DocumentoOficial documento, Secao secao) {
        List<String> termos = new ArrayList<>(TextoPortugues.termos(documento.getTitulo()));
        for (int i = 0; i < PESO_TITULO_SECAO; i++) {
            termos.addAll(TextoPortugues.termos(secao.titulo()));
        }
        termos.addAll(TextoPortugues.termos(secao.conteudo()));

        Map<String, Integer> frequencias = new HashMap<>();
        termos.forEach(termo -> frequencias.merge(termo, 1, Integer::sum));

        return new Trecho(
                documento.getId(), documento.getTitulo(), secao.titulo(), secao.conteudo(),
                frequencias, Math.max(termos.size(), 1));
    }

    private record Secao(String titulo, String conteudo) {
    }

    /**
     * Divide o Markdown em seções de nível 2+ ({@code ## Título}). O título de
     * nível 1 é ignorado (já é o título do documento) e o texto antes da
     * primeira seção vira um trecho sem título.
     */
    private static List<Secao> dividirEmSecoes(String markdown) {
        List<Secao> secoes = new ArrayList<>();
        String tituloAtual = null;
        StringBuilder corpo = new StringBuilder();

        for (String linha : markdown.split("\\R")) {
            String limpa = linha.strip();
            if (limpa.startsWith("#")) {
                int nivel = 0;
                while (nivel < limpa.length() && limpa.charAt(nivel) == '#') {
                    nivel++;
                }
                String titulo = limpa.substring(nivel).strip();
                if (nivel == 1) {
                    continue;
                }
                adicionarSecao(secoes, tituloAtual, corpo);
                tituloAtual = titulo.isEmpty() ? null : titulo;
                corpo.setLength(0);
            } else {
                corpo.append(linha).append('\n');
            }
        }
        adicionarSecao(secoes, tituloAtual, corpo);
        return secoes;
    }

    private static void adicionarSecao(List<Secao> secoes, String titulo, StringBuilder corpo) {
        String conteudo = corpo.toString().strip();
        if (!conteudo.isEmpty()) {
            secoes.add(new Secao(titulo, conteudo));
        }
    }
}
