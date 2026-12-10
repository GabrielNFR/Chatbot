package com.example.chatbot.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Ficha consolidada do cliente para o atendente (US 08).
 *
 * <p>Reúne identificação mascarada, histórico agregado e os últimos registros,
 * para o operador assumir a conversa sem consultar outra tela. O CPF aparece
 * sempre mascarado, como no restante do sistema.
 */
public record FichaClienteResponse(
        Long id,
        String nome,
        String cpfMascarado,
        String email,
        String telefone,
        LocalDateTime clienteDesde,
        long totalConversas,
        long conversasAnteriores,
        long totalSolicitacoes,
        long solicitacoesPendentes,
        List<ConversaHistoricoResumo> ultimasConversas,
        List<SolicitacaoHistoricoResumo> ultimasSolicitacoes) {
}
