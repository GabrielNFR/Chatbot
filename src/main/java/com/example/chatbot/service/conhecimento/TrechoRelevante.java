package com.example.chatbot.service.conhecimento;

/**
 * Trecho de um documento oficial que corresponde à pergunta da usuária.
 *
 * @param secao título da seção dentro do documento; {@code null} para o texto de abertura
 */
public record TrechoRelevante(
        Long documentoId,
        String documento,
        String secao,
        String conteudo,
        double pontuacao) {

    /** Referência legível da origem, exibida junto à resposta. */
    public String fonte() {
        return secao == null ? documento : documento + " › " + secao;
    }
}
