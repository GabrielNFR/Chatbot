package com.example.chatbot.model;

import com.example.chatbot.model.enums.StatusSolicitacao;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "tb_solicitacoes")
public class Solicitacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true,
            length = 40, updatable = false)
    private String protocolo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id",
            nullable = false, updatable = false)
    private Cliente cliente;

    @Column(nullable = false, length = 1000)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusSolicitacao status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime abertoEm;

    @Column(nullable = false)
    private LocalDateTime atualizadoEm;

    private LocalDateTime prazoPrevisto;

    protected Solicitacao() {
    }

    public Solicitacao(
            String protocolo,
            Cliente cliente,
            String descricao,
            LocalDateTime prazoPrevisto) {

        if (protocolo == null || protocolo.isBlank()) {
            throw new IllegalArgumentException(
                    "O protocolo e obrigatorio.");
        }

        if (protocolo.trim().length() > 40) {
            throw new IllegalArgumentException(
                    "O protocolo deve ter ate 40 caracteres.");
        }

        if (cliente == null) {
            throw new IllegalArgumentException(
                    "A solicitacao precisa de um cliente.");
        }

        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException(
                    "A descricao e obrigatoria.");
        }

        if (descricao.trim().length() > 1000) {
            throw new IllegalArgumentException(
                    "A descricao deve ter ate 1000 caracteres.");
        }

        this.protocolo = protocolo.trim();
        this.cliente = cliente;
        this.descricao = descricao.trim();
        this.status = StatusSolicitacao.ABERTA;
        this.abertoEm = LocalDateTime.now();
        this.atualizadoEm = this.abertoEm;
        this.prazoPrevisto = prazoPrevisto;
    }

    public void atualizarStatus(StatusSolicitacao novoStatus) {

        if (novoStatus == null) {
            throw new IllegalArgumentException(
                    "O novo status e obrigatorio.");
        }

        if (!estaPendente()) {
            throw new IllegalStateException(
                    "Uma solicitacao finalizada nao pode ser alterada.");
        }

        if (this.status == novoStatus) {
            return;
        }

        this.status = novoStatus;
        this.atualizadoEm = LocalDateTime.now();
    }

    public boolean estaPendente() {
        return status == StatusSolicitacao.ABERTA
                || status == StatusSolicitacao.EM_ANALISE
                || status == StatusSolicitacao.EM_ANDAMENTO;
    }

    public Long getId() {
        return id;
    }

    public String getProtocolo() {
        return protocolo;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public String getDescricao() {
        return descricao;
    }

    public StatusSolicitacao getStatus() {
        return status;
    }

    public LocalDateTime getAbertoEm() {
        return abertoEm;
    }

    public LocalDateTime getAtualizadoEm() {
        return atualizadoEm;
    }

    public LocalDateTime getPrazoPrevisto() {
        return prazoPrevisto;
    }
}