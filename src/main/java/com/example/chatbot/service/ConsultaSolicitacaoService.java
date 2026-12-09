package com.example.chatbot.service;

import com.example.chatbot.model.Solicitacao;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ConsultaSolicitacaoService {

    private final SolicitacaoService solicitacoes;

    private static final DateTimeFormatter FORMATO_DATA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Pattern PADRAO_PROTOCOLO =
            Pattern.compile(
                    "\\bprotocolo\\s*(?:n[º°.]?\\s*)?#?\\s*"
                    + "([a-zA-Z0-9-]{1,40})\\b",
                    Pattern.CASE_INSENSITIVE);

    public Optional<String> responder(
            Long clienteId, String pergunta) {

        if (pergunta == null || pergunta.isBlank()) {
            return Optional.empty();
        }

        String texto = normalizar(pergunta);

        boolean mencionaSolicitacao =
                texto.contains("protocolo")
                || texto.contains("solicitacao")
                || texto.contains("solicitacoes")
                || texto.contains("chamado");

        boolean desejaConsultar =
                texto.contains("status")
                || texto.contains("situacao")
                || texto.contains("andamento")
                || texto.contains("prazo")
                || texto.contains("consultar")
                || texto.contains("acompanhar")
                || texto.contains("pendente")
                || texto.contains("minhas")
                || texto.contains("meus")
                || texto.contains("meu")
                || texto.contains("tenho");

        if (!mencionaSolicitacao || !desejaConsultar) {
            return Optional.empty();
        }

        Matcher matcher = PADRAO_PROTOCOLO.matcher(pergunta);

        if (matcher.find()) {
            String protocolo = matcher.group(1);

            if (protocolo.chars().anyMatch(Character::isDigit)) {
                return Optional.of(
                        consultarProtocolo(clienteId, protocolo));
            }
        }

        if (texto.contains("pendente")
                || texto.contains("em aberto")) {

            return Optional.of(formatarLista(
                    solicitacoes.listarPendentes(clienteId),
                    true));
        }

        if (texto.contains("minhas")
                || texto.contains("meus")) {

            return Optional.of(formatarLista(
                    solicitacoes.listarSolicitacoes(clienteId),
                    false));
        }

        return Optional.of(
                "Informe o número do protocolo que deseja consultar "
                + "ou pergunte pelas suas solicitações pendentes.");
    }

    private String consultarProtocolo(
            Long clienteId, String protocolo) {

        return solicitacoes.consultarProtocolo(
                        clienteId, protocolo)
                .map(this::formatarSolicitacao)
                .orElse(
                        "Não encontrei esse protocolo entre suas "
                        + "solicitações. Confira o número informado.");
    }

    private String formatarLista(
            List<Solicitacao> lista, boolean somentePendentes) {

        if (lista.isEmpty()) {
            return somentePendentes
                    ? "Você não possui solicitações pendentes. "
                      + "Caso precise de ajuda, pode solicitar "
                      + "a abertura de um novo protocolo."
                    : "Não encontrei solicitações vinculadas "
                      + "ao seu cadastro. Caso precise, pode "
                      + "solicitar a abertura de um protocolo.";
        }

        StringBuilder resposta = new StringBuilder(
                somentePendentes
                        ? "Estas são suas solicitações pendentes:\n\n"
                        : "Estas são suas solicitações:\n\n");

        for (Solicitacao solicitacao : lista) {
            resposta.append(formatarSolicitacao(solicitacao))
                    .append("\n\n");
        }

        return resposta.toString().strip();
    }

    private String formatarSolicitacao(Solicitacao solicitacao) {

        String status = switch (solicitacao.getStatus()) {
            case ABERTA -> "Aberta";
            case EM_ANALISE -> "Em análise";
            case EM_ANDAMENTO -> "Em andamento";
            case RESOLVIDA -> "Resolvida";
            case CANCELADA -> "Cancelada";
        };

        String prazo = solicitacao.getPrazoPrevisto() == null
                ? "Ainda não informado"
                : solicitacao.getPrazoPrevisto()
                        .format(FORMATO_DATA);

        return "Protocolo: " + solicitacao.getProtocolo()
                + "\nDescrição: " + solicitacao.getDescricao()
                + "\nStatus: " + status
                + "\nAberto em: "
                + solicitacao.getAbertoEm().format(FORMATO_DATA)
                + "\nÚltima atualização: "
                + solicitacao.getAtualizadoEm().format(FORMATO_DATA)
                + "\nPrazo previsto: " + prazo;
    }

    private String normalizar(String texto) {
        return Normalizer.normalize(
                        texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}