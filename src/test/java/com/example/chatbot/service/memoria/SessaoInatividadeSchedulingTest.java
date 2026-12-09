package com.example.chatbot.service.memoria;

import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.Conversa;
import com.example.chatbot.model.Mensagem;
import com.example.chatbot.model.enums.DesfechoOperacional;
import com.example.chatbot.model.enums.RemetenteMensagem;
import com.example.chatbot.model.enums.StatusConversa;
import com.example.chatbot.model.enums.StatusPesquisaSatisfacao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@TestPropertySource(properties = {
        "app.sessao.encerramento-automatico.ativo=true",
        "app.sessao.verificacao-intervalo-ms=3600000"
})
class SessaoInatividadeSchedulingTest {

    @Autowired
    private ScheduledTaskHolder scheduledTaskHolder;

    @Test
    @DisplayName("registra a rotina agendada de encerramento por inatividade quando habilitada")
    void registraRotinaAgendada() {
        assertThat(scheduledTaskHolder.getScheduledTasks())
                .anyMatch(task -> task.getTask().toString().contains("verificarInatividadeAgendada"));
    }

    @Test
    @DisplayName("respeita limite exato de inatividade e preserva ultimaInteracaoEm ao encerrar")
    void regrasDeDominioDeInatividade() {
        Cliente cliente = new Cliente("Beatriz Lima", "444.555.666-77", "bia@exemplo.com", null);
        Conversa conversa = cliente.iniciarConversa("WEB");
        LocalDateTime ultimaInteracao = conversa.getUltimaInteracaoEm();
        Duration limite = Duration.ofMinutes(30);

        assertThat(conversa.inatividadeExcedida(limite, ultimaInteracao.plusMinutes(30))).isFalse();
        assertThat(conversa.inatividadeExcedida(limite, ultimaInteracao.plusMinutes(30).plusSeconds(1))).isTrue();
        assertThatThrownBy(() -> conversa.inatividadeExcedida(Duration.ZERO, ultimaInteracao))
                .isInstanceOf(IllegalArgumentException.class);

        LocalDateTime momentoEncerramento = ultimaInteracao.plusMinutes(31);
        Optional<Mensagem> aviso = conversa.encerrarPorInatividadeSeExcedida(
                limite, momentoEncerramento, SessaoInatividadeService.MENSAGEM_ENCERRAMENTO_INATIVIDADE);

        assertThat(aviso).isPresent();
        assertThat(aviso.get().getRemetente()).isEqualTo(RemetenteMensagem.SISTEMA);
        assertThat(conversa.getStatus()).isEqualTo(StatusConversa.ENCERRADA);
        assertThat(conversa.getDesfechoOperacional()).isEqualTo(DesfechoOperacional.NAO_RESOLVIDO);
        assertThat(conversa.getStatusPesquisaSatisfacao()).isEqualTo(StatusPesquisaSatisfacao.PENDENTE);
        assertThat(conversa.getEncerradaEm()).isEqualTo(momentoEncerramento);
        assertThat(conversa.getUltimaInteracaoEm()).isEqualTo(ultimaInteracao);
    }
}
