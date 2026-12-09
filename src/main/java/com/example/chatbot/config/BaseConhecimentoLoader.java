package com.example.chatbot.config;

import com.example.chatbot.model.DocumentoOficial;
import com.example.chatbot.repository.DocumentoOficialRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Carrega os documentos oficiais versionados em
 * {@code src/main/resources/base-conhecimento/*.md} quando a base está vazia.
 *
 * <p>Não sobrescreve nada: se já existir qualquer documento no banco (por
 * exemplo, cadastrado pela curadoria da US 09), o carregamento é ignorado.
 * Desligue com {@code BASE_CONHECIMENTO_CARREGAR_PADRAO=false}.
 *
 * <p>Formato do arquivo: a primeira linha {@code # Título} é o título do
 * documento; cada seção {@code ## Assunto} vira um trecho de busca.
 */
@Slf4j
@Component
public class BaseConhecimentoLoader implements ApplicationRunner {

    private static final String PADRAO_ARQUIVOS = "classpath*:base-conhecimento/*.md";

    private final DocumentoOficialRepository documentos;
    private final boolean carregarPadrao;

    public BaseConhecimentoLoader(
            DocumentoOficialRepository documentos,
            @Value("${app.base-conhecimento.carregar-padrao:true}") boolean carregarPadrao) {
        this.documentos = documentos;
        this.carregarPadrao = carregarPadrao;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (!carregarPadrao) {
            return;
        }
        if (documentos.count() > 0) {
            log.info("Base de conhecimento ja possui documentos; carregamento padrao ignorado.");
            return;
        }

        Resource[] arquivos = new PathMatchingResourcePatternResolver().getResources(PADRAO_ARQUIVOS);
        List<DocumentoOficial> carregados = new ArrayList<>();
        Arrays.stream(arquivos)
                .sorted(Comparator.comparing(arquivo -> String.valueOf(arquivo.getFilename())))
                .forEach(arquivo -> carregados.add(ler(arquivo)));

        documentos.saveAll(carregados);
        log.info("Base de conhecimento carregada com {} documento(s) oficial(is).", carregados.size());
    }

    private static DocumentoOficial ler(Resource arquivo) {
        try {
            String texto = arquivo.getContentAsString(StandardCharsets.UTF_8).strip();
            String primeiraLinha = texto.lines().findFirst().orElse("").strip();
            String titulo = primeiraLinha.startsWith("# ")
                    ? primeiraLinha.substring(2).strip()
                    : nomeSemExtensao(arquivo);
            return new DocumentoOficial(titulo, texto);
        } catch (IOException e) {
            throw new UncheckedIOException("Nao foi possivel ler " + arquivo.getFilename(), e);
        }
    }

    private static String nomeSemExtensao(Resource arquivo) {
        String nome = String.valueOf(arquivo.getFilename());
        int ponto = nome.lastIndexOf('.');
        return ponto > 0 ? nome.substring(0, ponto) : nome;
    }
}
