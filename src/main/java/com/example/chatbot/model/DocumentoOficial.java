package com.example.chatbot.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Documento homologado pela organização que fundamenta as respostas do
 * assistente (US 02). Somente documentos ativos são consultados; revogar um
 * documento o retira das respostas imediatamente (base para a US 09).
 */
@Entity
@Table(name = "tb_documentos_oficiais")
public class DocumentoOficial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String titulo;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String conteudo;

    @Column(nullable = false)
    private boolean ativo;

    @Column(nullable = false)
    private LocalDateTime atualizadoEm;

    protected DocumentoOficial() {
    }

    public DocumentoOficial(String titulo, String conteudo) {
        atualizar(titulo, conteudo);
        this.ativo = true;
    }

    public void atualizar(String novoTitulo, String novoConteudo) {
        if (novoTitulo == null || novoTitulo.isBlank()) {
            throw new IllegalArgumentException("O titulo do documento e obrigatorio.");
        }
        if (novoTitulo.strip().length() > 200) {
            throw new IllegalArgumentException("O titulo do documento deve ter ate 200 caracteres.");
        }
        if (novoConteudo == null || novoConteudo.isBlank()) {
            throw new IllegalArgumentException("O conteudo do documento e obrigatorio.");
        }
        this.titulo = novoTitulo.strip();
        this.conteudo = novoConteudo.strip();
        this.atualizadoEm = LocalDateTime.now();
    }

    public void revogar() {
        this.ativo = false;
        this.atualizadoEm = LocalDateTime.now();
    }

    public void reativar() {
        this.ativo = true;
        this.atualizadoEm = LocalDateTime.now();
    }

    public boolean estaAtivo() {
        return ativo;
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getConteudo() {
        return conteudo;
    }

    public LocalDateTime getAtualizadoEm() {
        return atualizadoEm;
    }
}
