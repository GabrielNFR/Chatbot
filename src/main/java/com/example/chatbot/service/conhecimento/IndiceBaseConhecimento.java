package com.example.chatbot.service.conhecimento;

import com.example.chatbot.model.DocumentoOficial;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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

    public List<TrechoRelevante> buscar(String pergunta, double coberturaMinima, int limite) {
        Set<String> consulta = new LinkedHashSet<>(TextoPortugues.termos(pergunta));
        if (consulta.isEmpty() || trechos.isEmpty()) {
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
                encontrados.add(new TrechoRelevante(
                        trecho.documentoId(), trecho.documento(), trecho.secao(), trecho.conteudo(), pontuacao));
            }
        }

        return encontrados.stream()
                .sorted(Comparator.comparingDouble(TrechoRelevante::pontuacao).reversed())
                .limit(Math.max(limite, 1))
                .toList();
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
