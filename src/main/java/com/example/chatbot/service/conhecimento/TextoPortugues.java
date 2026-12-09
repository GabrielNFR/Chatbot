package com.example.chatbot.service.conhecimento;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normalização de texto em português para a busca na base oficial: remove
 * acentos, descarta palavras sem valor de busca (stopwords, saudações) e reduz
 * cada palavra a um radical simples, para que "senhas" encontre "senha" e
 * "chamados" encontre "chamado".
 */
final class TextoPortugues {

    private static final Pattern PALAVRA = Pattern.compile("[a-z0-9]+");
    private static final Pattern ACENTOS = Pattern.compile("\\p{M}+");
    private static final int TAMANHO_MAXIMO_RADICAL = 5;

    private static final Set<String> PRONOMES_CONTEXTUAIS = Set.of(
            "ele", "ela", "eles", "elas",
            "dele", "dela", "deles", "delas",
            "nele", "nela", "neles", "nelas",
            "isso", "isto", "aquilo",
            "disso", "disto", "daquilo",
            "nisso", "nisto", "naquilo",
            "esse", "essa", "esses", "essas",
            "desse", "dessa", "desses", "dessas",
            "nesse", "nessa", "nesses", "nessas",
            "este", "esta", "estes", "estas",
            "deste", "desta", "destes", "destas",
            "neste", "nesta", "nestes", "nestas",
            "aquele", "aquela", "aqueles", "aquelas",
            "daquele", "daquela", "daqueles", "daquelas",
            "naquele", "naquela", "naqueles", "naquelas",
            "lo", "la", "los", "las",
            "mesmo", "mesma", "mesmos", "mesmas");

    private static final List<String> INICIOS_CONTINUACAO = List.of(
            "e o ", "e a ", "e os ", "e as ", "e se ", "e para ", "e pra ",
            "e qual ", "e quais ", "e como ", "e quando ", "e quanto ", "e quanta ",
            "e quantos ", "e quantas ", "e no ", "e na ", "e nos ", "e nas ",
            "e ao ", "e aos ", "e sobre ", "e por ", "e com ", "e em ", "mas e ");

    private static final Set<String> STOPWORDS = Set.of(
            "a", "o", "as", "os", "um", "uma", "uns", "umas", "de", "da", "do", "das", "dos",
            "em", "na", "no", "nas", "nos", "num", "numa", "por", "para", "pra", "pro", "com",
            "sem", "ao", "aos", "pelo", "pela", "pelos", "pelas", "e", "ou", "se", "que", "qual",
            "quais", "quando", "onde", "como", "quanto", "quanta", "quantos", "quantas", "porque",
            "eu", "voce", "voces", "vc", "ele", "ela", "eles", "elas", "dele", "dela", "deles",
            "delas", "nele", "nela", "neles", "nelas", "meu", "minha", "meus", "minhas", "seu",
            "sua", "seus", "suas", "me", "te", "lhe", "lo", "la", "los", "las", "isso", "isto",
            "aquilo", "disso", "disto", "daquilo", "nisso", "nisto", "naquilo", "esse", "essa",
            "esses", "essas", "desse", "dessa", "desses", "dessas", "nesse", "nessa", "nesses",
            "nessas", "este", "esta", "estes", "estas", "deste", "desta", "destes", "destas",
            "neste", "nesta", "nestes", "nestas", "aquele", "aquela", "aqueles", "aquelas",
            "daquele", "daquela", "daqueles", "daquelas", "naquele", "naquela", "naqueles",
            "naquelas", "mesmo", "mesma", "mesmos", "mesmas", "ai", "ca", "so", "mais", "muito",
            "muita", "ja", "nao", "sim", "tem", "ter", "tenho", "ha", "ser", "sou", "foi", "era",
            "for", "seja", "estou", "estao", "sao", "fazer", "faco", "faz", "posso", "pode",
            "podem", "poderia", "quero", "queria", "gostaria", "preciso", "precisa", "saber",
            "sobre", "algum", "alguma", "oi", "ola", "bom", "boa", "dia", "tarde", "noite",
            "obrigado", "obrigada", "tudo", "bem", "favor", "ajuda", "ajudar", "duvida", "lia",
            "assistente", "tb", "aqui", "ali", "entao", "tambem", "ainda", "apenas", "algo",
            "coisa", "nosso", "nossa", "mas");

    private TextoPortugues() {
    }

    static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcentos = ACENTOS.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD)).replaceAll("");
        return semAcentos.toLowerCase(Locale.ROOT);
    }

    /** Termos de busca (radicais) do texto, na ordem em que aparecem, com repetições. */
    static List<String> termos(String texto) {
        List<String> termos = new ArrayList<>();
        Matcher matcher = PALAVRA.matcher(normalizar(texto));
        while (matcher.find()) {
            String palavra = matcher.group();
            if (palavra.length() < 2 || STOPWORDS.contains(palavra)) {
                continue;
            }
            String radical = radical(palavra);
            if (!STOPWORDS.contains(radical)) {
                termos.add(radical);
            }
        }
        return termos;
    }

    /**
     * Indica se a mensagem utiliza pronomes anafóricos (ex.: "dele", "disso",
     * "ela", "esse") ou conectivos de continuação ("e o prazo?", "e se ...")
     * que dependem do contexto imediato da conversa (US 03).
     */
    static boolean possuiReferenciaContextual(String texto) {
        String normalizado = normalizar(texto).strip();
        if (normalizado.isEmpty()) {
            return false;
        }
        for (String inicio : INICIOS_CONTINUACAO) {
            if (normalizado.startsWith(inicio)) {
                return true;
            }
        }
        Matcher matcher = PALAVRA.matcher(normalizado);
        while (matcher.find()) {
            if (PRONOMES_CONTEXTUAIS.contains(matcher.group())) {
                return true;
            }
        }
        return false;
    }

    static String radical(String palavra) {
        String radical = palavra;
        if (radical.length() > 4) {
            if (radical.endsWith("oes") || radical.endsWith("aes")) {
                radical = radical.substring(0, radical.length() - 3) + "ao";
            } else if (radical.endsWith("ns")) {
                radical = radical.substring(0, radical.length() - 2) + "m";
            } else if (radical.endsWith("s")) {
                radical = radical.substring(0, radical.length() - 1);
            }
        }
        return radical.length() > TAMANHO_MAXIMO_RADICAL
                ? radical.substring(0, TAMANHO_MAXIMO_RADICAL)
                : radical;
    }
}
