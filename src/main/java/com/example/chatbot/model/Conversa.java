package com.example.chatbot.model;

import com.example.chatbot.model.enums.RemetenteMensagem;
import com.example.chatbot.model.enums.StatusConversa;
import com.example.chatbot.model.enums.DesfechoOperacional;
import com.example.chatbot.model.enums.StatusAtendimento;
import com.example.chatbot.model.enums.StatusPesquisaSatisfacao;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "tb_conversas")
public class Conversa {

    private static final Duration TEMPO_MAXIMO_INATIVIDADE = Duration.ofMinutes(30);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false, updatable = false)
    private Cliente cliente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chatbot_id", updatable = false)
    private Chatbot chatbot;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatusConversa status;

    @Column(nullable = false, length = 30, updatable = false)
    private String canal;

    @Column(nullable = false, updatable = false)
    private LocalDateTime iniciadaEm;

    @Column(nullable = false)
    private LocalDateTime ultimaInteracaoEm;

    private LocalDateTime encerradaEm;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private DesfechoOperacional desfechoOperacional;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private StatusPesquisaSatisfacao statusPesquisaSatisfacao;

    private LocalDateTime pesquisaDisparadaEm;

    private Integer notaSatisfacao;

    @Column(length = 1000)
    private String comentarioSatisfacao;

    @Column(length = 500)
    private String motivoTransferencia;

    @OneToMany(mappedBy = "conversa", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("enviadaEm ASC")
    private List<Mensagem> mensagens = new ArrayList<>();

    @OneToOne(mappedBy = "conversa", fetch = FetchType.LAZY)
    private Atendimento atendimento;

    protected Conversa() {
    }

    Conversa(Cliente cliente, String canal) {
        this(cliente, null, canal);
    }

    Conversa(Cliente cliente, Chatbot chatbot, String canal) {
        if (cliente == null) {
            throw new IllegalArgumentException("A conversa precisa estar vinculada a um cliente.");
        }
        if (canal == null || canal.isBlank()) {
            throw new IllegalArgumentException("O canal da conversa e obrigatorio.");
        }
        this.cliente = cliente;
        this.chatbot = chatbot;
        this.canal = canal.trim().toUpperCase();
        this.status = StatusConversa.ATIVA;
        this.iniciadaEm = LocalDateTime.now();
        this.ultimaInteracaoEm = this.iniciadaEm;
    }

    public Mensagem registrarMensagem(RemetenteMensagem remetente, String conteudo) {
        exigirNaoEncerrada();
        if (remetente == RemetenteMensagem.CHATBOT && !estaAtiva()) {
            throw new IllegalStateException("O chatbot está suspenso durante o atendimento humano.");
        }
        Mensagem mensagem = new Mensagem(this, remetente, conteudo);
        this.mensagens.add(mensagem);
        this.ultimaInteracaoEm = mensagem.getEnviadaEm();
        return mensagem;
    }

    public String getMotivoTransferencia() {
        return motivoTransferencia;
    }

    public void transferirParaAtendimentoHumano() {
        transferirParaAtendimentoHumano("Encaminhamento para atendimento humano");
    }

    public void transferirParaAtendimentoHumano(String motivo) {
        if (!estaAtiva()) {
            throw new IllegalStateException("Somente conversas ativas podem entrar na fila.");
        }
        if (motivo == null || motivo.isBlank() || motivo.strip().length() > 500) {
            throw new IllegalArgumentException("Informe um motivo de até 500 caracteres.");
        }
        this.motivoTransferencia = motivo.strip();
        this.status = StatusConversa.AGUARDANDO_ATENDIMENTO_HUMANO;
        this.ultimaInteracaoEm = LocalDateTime.now();
    }

    public void assumirPorAtendente() {
        if (status != StatusConversa.AGUARDANDO_ATENDIMENTO_HUMANO) {
            throw new IllegalStateException("A conversa nao esta aguardando atendimento humano.");
        }
        this.status = StatusConversa.EM_ATENDIMENTO_HUMANO;
        this.ultimaInteracaoEm = LocalDateTime.now();
    }

    public Atendimento abrirAtendimento(Atendente atendente) {
        if (status != StatusConversa.AGUARDANDO_ATENDIMENTO_HUMANO) {
            throw new IllegalStateException("A conversa nao esta aguardando atendimento humano.");
        }
        if (atendimento != null) {
            throw new IllegalStateException("A conversa ja possui um atendimento.");
        }
        if (atendente == null || !atendente.estaAtivo()) {
            throw new IllegalArgumentException("O atendente deve estar ativo.");
        }

        Atendimento novoAtendimento = new Atendimento(this, atendente);
        this.atendimento = novoAtendimento;
        this.status = StatusConversa.EM_ATENDIMENTO_HUMANO;
        this.ultimaInteracaoEm = LocalDateTime.now();
        atendente.registrarAtendimento(novoAtendimento);
        return novoAtendimento;
    }

    public void encerrar() {
        exigirNaoEncerrada();
        if (atendimento != null && atendimento.getStatus() == StatusAtendimento.RESOLVIDO) {
            encerrar(DesfechoOperacional.RESOLVIDO_ATENDENTE);
        } else if (estaAtiva()) {
            encerrar(DesfechoOperacional.RESOLVIDO_ASSISTENTE);
        } else {
            encerrar(DesfechoOperacional.NAO_RESOLVIDO);
        }
    }

    private void encerrar(DesfechoOperacional desfecho) {
        encerrar(desfecho, LocalDateTime.now());
    }

    private void encerrar(DesfechoOperacional desfecho, LocalDateTime momento) {
        exigirNaoEncerrada();
        desfechoOperacional = desfecho;
        this.status = StatusConversa.ENCERRADA;
        this.encerradaEm = momento;
        this.statusPesquisaSatisfacao = StatusPesquisaSatisfacao.PENDENTE;
        this.pesquisaDisparadaEm = this.encerradaEm;
        if (atendimento != null) {
            atendimento.encerrarPorConversa();
        }
    }

    public void registrarSatisfacao(int nota, String comentario) {
        if (!encerrada() || statusPesquisaSatisfacao != StatusPesquisaSatisfacao.PENDENTE) {
            throw new IllegalStateException("A pesquisa nao esta disponivel para esta conversa.");
        }
        if (nota < 1 || nota > 5) {
            throw new IllegalArgumentException("A nota deve estar entre 1 e 5.");
        }
        if (comentario != null && comentario.length() > 1000) {
            throw new IllegalArgumentException("O comentario deve ter no maximo 1000 caracteres.");
        }
        this.notaSatisfacao = nota;
        this.comentarioSatisfacao = comentario == null || comentario.isBlank() ? null : comentario.strip();
        this.statusPesquisaSatisfacao = StatusPesquisaSatisfacao.RESPONDIDA;
    }

    public boolean encerrarSeInativa() {
        return encerrarSeInativa(TEMPO_MAXIMO_INATIVIDADE, LocalDateTime.now());
    }

    public boolean encerrarSeInativa(Duration tempoMaximo) {
        return encerrarSeInativa(tempoMaximo, LocalDateTime.now());
    }

    public boolean encerrarSeInativa(Duration tempoMaximo, LocalDateTime referencia) {
        if (encerrada() || !inatividadeExcedida(tempoMaximo, referencia)) {
            return false;
        }
        encerrar(DesfechoOperacional.NAO_RESOLVIDO, referencia);
        return true;
    }

    /**
     * Encerra a conversa automaticamente caso o limite de inatividade tenha
     * sido ultrapassado, registrando opcionalmente uma mensagem de {@code SISTEMA}
     * sem alterar {@code ultimaInteracaoEm} (US 03).
     */
    public Optional<Mensagem> encerrarPorInatividadeSeExcedida(
            Duration tempoMaximo,
            LocalDateTime referencia,
            String mensagemEncerramento) {
        if (encerrada() || !inatividadeExcedida(tempoMaximo, referencia)) {
            return Optional.empty();
        }
        Mensagem aviso = null;
        if (mensagemEncerramento != null && !mensagemEncerramento.isBlank()) {
            aviso = new Mensagem(this, RemetenteMensagem.SISTEMA, mensagemEncerramento);
            this.mensagens.add(aviso);
        }
        encerrar(DesfechoOperacional.NAO_RESOLVIDO, referencia);
        return Optional.ofNullable(aviso);
    }

    public boolean inatividadeExcedida() {
        return inatividadeExcedida(TEMPO_MAXIMO_INATIVIDADE, LocalDateTime.now());
    }

    public boolean inatividadeExcedida(Duration tempoMaximo) {
        return inatividadeExcedida(tempoMaximo, LocalDateTime.now());
    }

    public boolean inatividadeExcedida(Duration tempoMaximo, LocalDateTime referencia) {
        if (tempoMaximo == null || tempoMaximo.isZero() || tempoMaximo.isNegative()) {
            throw new IllegalArgumentException("O tempo maximo de inatividade deve ser positivo.");
        }
        if (referencia == null) {
            throw new IllegalArgumentException("O instante de referencia e obrigatorio.");
        }
        return Duration.between(ultimaInteracaoEm, referencia).compareTo(tempoMaximo) > 0;
    }

    public boolean estaAtiva() {
        return status == StatusConversa.ATIVA;
    }

    public boolean emAtendimentoHumano() {
        return status == StatusConversa.EM_ATENDIMENTO_HUMANO;
    }

    public boolean encerrada() {
        return status.encerrada();
    }

    private void exigirNaoEncerrada() {
        if (encerrada()) {
            throw new IllegalStateException("A conversa ja foi encerrada.");
        }
    }

    public List<Mensagem> getMensagens() {
        return Collections.unmodifiableList(mensagens);
    }

    public Long getId() {
        return id;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public Chatbot getChatbot() {
        return chatbot;
    }

    public Atendimento getAtendimento() {
        return atendimento;
    }

    public StatusConversa getStatus() {
        return status;
    }

    public String getCanal() {
        return canal;
    }

    public LocalDateTime getIniciadaEm() {
        return iniciadaEm;
    }

    public LocalDateTime getUltimaInteracaoEm() {
        return ultimaInteracaoEm;
    }

    public LocalDateTime getEncerradaEm() {
        return encerradaEm;
    }

    public DesfechoOperacional getDesfechoOperacional() {
        return desfechoOperacional;
    }

    public StatusPesquisaSatisfacao getStatusPesquisaSatisfacao() {
        return statusPesquisaSatisfacao;
    }

    public LocalDateTime getPesquisaDisparadaEm() {
        return pesquisaDisparadaEm;
    }

    public Integer getNotaSatisfacao() {
        return notaSatisfacao;
    }

    public String getComentarioSatisfacao() {
        return comentarioSatisfacao;
    }
}
