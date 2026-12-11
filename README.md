# Chatbot 

Aplicação backend **Spring Boot**, construída com Java 21 e Maven. Persistência via JPA/Hibernate em banco **PostgreSQL**, com modelo de domínio rico (Cliente → Conversa → Mensagem) aplicando encapsulamento e relacionamentos.

---

## Tech Stack

| Camada | Tecnologia | Versão | Finalidade |
|---|---|---|---|
| Linguagem | Java (JDK) | 21 | Runtime da aplicação |
| Framework | Spring Boot | 4.1.1 | Base da aplicação / autoconfiguração |
| Build | Maven (com Wrapper `mvnw`) | 3.9.16 | Build e gerenciamento de dependências |
| Web | Spring Web MVC | starter `spring-boot-starter-webmvc` | API REST (controllers, HTTP) |
| Persistência | Spring Data JPA | starter `spring-boot-starter-data-jpa` | Camada de acesso a dados / repositórios |
| ORM | Hibernate ORM | 7.4.5.Final* | Mapeamento objeto-relacional |
| Banco de dados | PostgreSQL | 16 | Banco da aplicação (runtime) |
| Banco de dados (testes) | H2 | 2.4.240* | Banco em memória, escopo `test` |
| Console do banco | Adminer | latest | Interface web em `http://localhost:8081` |
| Health check | Spring Boot Actuator | starter `spring-boot-starter-actuator` | `/actuator/health` para o load balancer |
| Container | Docker + Docker Compose | — | Build da imagem e stack local completa |
| Validação | Bean Validation | starter `spring-boot-starter-validation` | Validação de DTOs/entidades (`@Valid`, `@NotBlank`…) |
| Redução de código | Lombok | (plugin) | Getters/setters/construtores automáticos |
| Dev | Spring Boot DevTools | starter `spring-boot-devtools` | Auto-restart / hot reload em desenvolvimento |
| Servidor embutido | Apache Tomcat | 11.0.24* | Servlet container embutido (porta 8080) |
| Testes | Spring Boot Test Starters | `-data-jpa-test`, `-validation-test`, `-webmvc-test` | Testes de contexto/Web/Data/Validação |

> \* Versões reportadas em tempo de execução pelos logs do Spring Boot (gerenciadas pelo BOM do Spring Boot 4.1.1 — não fixadas manualmente no `pom.xml`).

### Starter usados no `pom.xml`

- `spring-boot-starter-webmvc` — API REST
- `spring-boot-starter-data-jpa` — JPA + Hibernate
- `spring-boot-starter-validation` — Bean Validation
- `spring-boot-starter-actuator` — health check
- `spring-boot-devtools` — hot reload (runtime, opcional)
- `org.postgresql:postgresql` — driver do banco (runtime)
- `com.h2database:h2` — banco em memória (escopo `test`)
- `org.projectlombok:lombok` — código boilerplate
- `*-test` starters — testes (JUnit + Spring Test)

---

## Estrutura do projeto

```
src/main/java/com/example/chatbot/
├── ChatbotApplication.java           # Classe principal (@SpringBootApplication)
├── config/
│   ├── CorsConfig.java               # CORS para o frontend
│   └── CorsProperties.java           # Propriedades app.cors.*
└── model/
    ├── Cliente.java                  # Cliente e suas conversas
    ├── Atendente.java                # Atendente e seus atendimentos
    ├── Chatbot.java                  # Chatbot que inicia conversas
    ├── Conversa.java                 # Sessão de conversa
    ├── Mensagem.java                 # Mensagem (imutável)
    ├── Atendimento.java              # Atendimento humano de uma conversa
    └── enums/
        ├── RemetenteMensagem.java
        ├── StatusConversa.java
        └── StatusAtendimento.java

src/main/resources/
├── application.properties            # Configuração padrão (PostgreSQL, CORS)
├── application-prod.properties       # Perfil de produção
└── static/index.html                 # Página inicial

src/test/java/com/example/chatbot/
├── ChatbotApplicationTests.java
├── config/CorsConfigTest.java        # Testes de preflight de CORS
└── model/AtendimentoTest.java        # Testes dos fluxos de chatbot e atendimento

Dockerfile                            # Build multi-stage da imagem
docker-compose.yml                    # PostgreSQL + Adminer + aplicação
pom.xml / mvnw / mvnw.cmd             # Build Maven
```

---

## Como executar

Pré-requisito: **JDK 21** configurado no ambiente. O Maven Wrapper usa o JDK definido em `JAVA_HOME` e baixa o Maven 3.9.16 definido em `.mvn/wrapper/maven-wrapper.properties`; não é necessário instalar Maven globalmente.

No Windows, configure `JAVA_HOME` para a pasta do JDK 21 e inclua `%JAVA_HOME%\bin` no `PATH`. Para configurar o JDK instalado no perfil do usuário, execute no PowerShell, substituindo o caminho pela pasta onde o JDK 21 está instalado:

```powershell
$jdkHome = "C:\caminho\para\jdk-21"
[Environment]::SetEnvironmentVariable("JAVA_HOME", $jdkHome, "User")
$jdkBin = Join-Path $jdkHome "bin"
$userPath = [Environment]::GetEnvironmentVariable("Path", "User")
if (($userPath -split ";") -notcontains $jdkBin) {
    [Environment]::SetEnvironmentVariable("Path", "$userPath;$jdkBin", "User")
}
```

Feche e reabra o terminal e confirme o JDK de `JAVA_HOME` e a versão do Maven Wrapper:

```powershell
& "$env:JAVA_HOME\bin\java.exe" -version
.\mvnw.cmd -version
```

O Java selecionado por `JAVA_HOME` deve ser a versão 21 e o Maven Wrapper deve indicar Maven 3.9.16. Se `java -version` simples exibir outra instalação, confira a ordem dos JDKs no `PATH` do Windows.

```bash
# Windows (PowerShell)
.\mvnw.cmd spring-boot:run

# Linux / macOS
./mvnw spring-boot:run
```

A aplicação sobe em **http://localhost:8080** (Tomcat, porta 8080).

> Alternativa via VS Code: abra a **Spring Boot Dashboard** → seção **Apps** → botão **▶ Run** no item `chatbot`.

---

## Docker

A imagem é construída em dois estágios — build com Maven e runtime com JRE 21 — e o cache de dependências do Maven fica em um volume do BuildKit, evitando rebaixar tudo a cada build.

```bash
docker compose up --build -d      # sobe banco + Adminer + aplicacao
docker compose ps
docker compose logs -f app
docker compose down               # para tudo
docker compose down -v            # para e apaga o volume do banco
```

---

## Deploy

O CI **não publica a imagem nem faz deploy**: ele testa e constrói a imagem sem `push`. A atualização do servidor é feita no próprio host.

### Layout no servidor

São **dois clones independentes**, lado a lado. O compose fica no repositório do backend e constrói o frontend a partir da pasta irmã:

```text
/app/
├── Chatbot/            # backend — rode o compose daqui
│   ├── docker-compose.prod.yml
│   └── .env            # credenciais, ignorado pelo Git
└── ChatbotFront/       # frontend — nome da pasta configurável
    ├── Dockerfile
    └── nginx.conf
```

```bash
git clone https://github.com/GabrielNFR/Chatbot.git
git clone https://github.com/GabrielNFR/Chatbot-frontend.git ChatbotFront
```

O nome da pasta do frontend precisa bater com o que o compose usa. Se você clonou com o nome do repositório (`Chatbot-frontend`), defina no `.env`:

```bash
FRONT_DIR=../Chatbot-frontend
```

| Serviço | Porta no host | Build |
|---|---|---|
| `front` (Nginx) | `80` | `${FRONT_DIR:-../ChatbotFront}` |
| `app` (Spring) | nenhuma — só `app:8080` na rede interna | `.` (raiz do backend) |

Atualizar apenas um dos lados:

```bash
cd Chatbot
git pull                        # so o backend
git -C ../ChatbotFront pull     # so o frontend
docker compose -f docker-compose.prod.yml up -d --build front   # 'app' para o outro
```

> O bundle do front é gerado em **build time**: mudar `.env.production` (`VITE_USAR_MOCK`, `VITE_API_URL`) só vale com `--build` no serviço `front` — reiniciar o container não aplica.

### 1. Credenciais (uma vez, no servidor)

O `docker compose` lê um `.env` na pasta dos arquivos de compose. Ele está no `.gitignore`:

```bash
cp .env.example .env
# preencha DB_PASSWORD e, se for ligar o assistente, as variaveis do modelo
```

### 2. Atualizar a aplicação

```bash
git pull
docker compose -f docker-compose.prod.yml up -d --build
```

### 3. Conferir

```bash
docker compose -f docker-compose.prod.yml ps
curl -s localhost/actuator/health        # {"status":"UP"}
docker compose -f docker-compose.prod.yml logs -f app
```

O container `front` (Nginx) publica a porta **80** e encaminha `/api` para o backend; o backend não publica porta no host.

### Ligar o assistente com LLM

Sem `MODEL_API_KEY` a aplicação sobe normalmente e responde pela redação extrativa (US 02). Para ligar o modelo, preencha no `.env`:

```bash
SPRING_AI_MODEL_CHAT=openai
META_MODEL_API_URL=https://api.groq.com/openai/v1
META_MODEL_ID=llama-3.3-70b-versatile
MODEL_API_KEY=<chave>
```

Depois, sem `--build` (só o ambiente mudou):

```bash
docker compose -f docker-compose.prod.yml up -d
```

> Qualquer provedor compatível com a API da OpenAI serve: mudam apenas `META_MODEL_API_URL` e `META_MODEL_ID`. Com Ollama, a `MODEL_API_KEY` não pode ficar vazia — use um valor qualquer.

---

## Testes

```bash
.\mvnw.cmd test
```

---

## Banco de dados (PostgreSQL)

O banco roda em container, junto com o Adminer para inspeção:

```bash
docker compose up -d
```

| Serviço | Porta | Credenciais |
|---|---|---|
| PostgreSQL 16 | `5432` | banco `chatbot`, usuário `postgres`, senha `postgres` |
| Adminer | `8081` | Sistema `PostgreSQL`, Servidor `db` |

A conexão é configurável por variáveis de ambiente: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` e `DB_PASSWORD` (padrões `localhost`, `5432`, `chatbot`, `postgres`, `postgres`).

> Nos **testes** o banco é o **H2 em memória** (`jdbc:h2:mem:testdb`), então `.\mvnw.cmd test` não precisa de Docker.

---

## Modelo de domínio

```mermaid
classDiagram
    Cliente "1" --> "N" Conversa : possui
    Conversa "1" --> "N" Mensagem : contém
    Chatbot "1" --> "N" Conversa : inicia
    Conversa "1" --> "0..1" Atendimento : recebe
    Atendente "1" --> "N" Atendimento : realiza
    Cliente "1" --> "0..*" Solicitacao : possui
```

| Entidade | Papel |
|---|---|
| `Cliente` | Pessoa atendida e dona das conversas. O CPF nunca é exposto por completo — apenas via `getCpfMascarado()` |
| `Chatbot` | Inicia conversas para clientes enquanto estiver ativo |
| `Conversa` | Sessão do cliente; controla seu ciclo de vida e pode ser transferida para atendimento humano |
| `Mensagem` | Imutável; criada apenas por `Conversa.registrarMensagem(...)` |
| `Atendente` | Pessoa que assume conversas aguardando atendimento humano |
| `Atendimento` | Vincula uma conversa a um atendente e controla resolução e encerramento |
| `Solicitacao` | Solicitação vinculada a um cliente, identificada por protocolo único, com status atual, datas e prazo previsto |

Os construtores de `Conversa`, `Mensagem` e `Atendimento` são de pacote e as coleções são expostas como listas imutáveis. Os métodos de domínio mantêm os relacionamentos e impedem a abertura de atendimento para conversas que não aguardam um atendente.

---

## Acolhimento e identificação da usuária (US 01)

A tela de entrada é servida por duas rotas. A saudação sai da persona da US 09 — nome, papel e tom mudam por curadoria, não por código.

`GET /api/acolhimento` devolve a persona, as mensagens de saudação, o canal e a lista de identificadores aceitos (CPF, e-mail e código de acesso). Com `app.acolhimento.requer-identificacao=false`, a lista vem vazia e a saudação não menciona identificação.

`POST /api/identificacao` recebe `{ "tipo": "CPF|EMAIL|CODIGO", "valor": "..." }` e devolve o cliente reconhecido. O valor é normalizado (CPF só dígitos, e-mail em minúsculas, código em maiúsculas) e **revalidado no servidor**: CPF pelos dígitos verificadores, e-mail pelo formato e código de 6 a 20 caracteres. A validação do front é conveniência de interface, não garantia.

| Situação | Status |
|---|---|
| Identificado | `200` + cliente |
| Valor com formato inválido | `400` |
| Formato válido, sem cadastro | `404` |

O identificador nunca volta completo: `cpfMascarado` é sempre `***.***.***-XX` e `identificadorUsado.valorMascarado` mascara o que foi digitado.

| Peça | Papel |
|---|---|
| `service/identificacao/AcolhimentoService` | Monta o acolhimento a partir da persona e resolve a identificação |
| `service/identificacao/Identificador` | Normalização, dígitos verificadores, máscara e mensagens |
| `model/Cliente#codigoAcesso` | Código opcional de acesso (`uk_clientes_codigo_acesso`) |

Credenciais do seed de desenvolvimento:

| Identificador | Valor |
|---|---|
| CPF | `123.456.789-09` (Mariana) |
| E-mail | `mariana.souza@exemplo.com` |
| Código | `MARIANA2026` |

> Os CPFs do seed são válidos pelos dígitos verificadores — sem isso o próprio servidor recusaria a identificação.

| Propriedade | Padrão | Variável de ambiente |
|---|---|---|
| `app.acolhimento.requer-identificacao` | `true` | `ACOLHIMENTO_REQUER_IDENTIFICACAO` |

---

## Base de diretrizes oficiais (US 02)

Quando a cliente envia uma mensagem em uma conversa `ATIVA`, a assistente responde **somente com base nos documentos oficiais ativos** e cita a fonte. Sem correspondência na base, ela declara que não encontrou a informação e sugere reformular ou pedir atendimento humano — nunca especula. Em conversas na fila ou em atendimento humano, ela não responde (US 07).

| Peça | Papel |
|---|---|
| `model/DocumentoOficial` | Documento homologado (`tb_documentos_oficiais`), com flag `ativo` — revogar tira o documento das respostas na hora |
| `config/BaseConhecimentoLoader` | Na inicialização, se a tabela estiver vazia, carrega `src/main/resources/base-conhecimento/*.md` |
| `service/conhecimento/IndiceBaseConhecimento` | Divide cada documento em trechos (uma seção `##` por trecho) e busca por BM25 em português (sem acento, stopwords, radical) |
| `service/conhecimento/AssistenteService` | Monta a resposta: trecho oficial mais relevante + `Fonte: Documento › Seção` |

O contrato não mudou: `POST /api/conversas/{id}/mensagens` devolve a mensagem da cliente; a resposta `CHATBOT` entra no histórico (`GET .../mensagens`).

> Os arquivos em `base-conhecimento/` são **conteúdo de exemplo** — substitua pelas diretrizes reais. Formato: primeira linha `# Título do documento`, depois seções `## Assunto` curtas e autocontidas (cada seção vira uma resposta).

| Propriedade | Padrão | Variável de ambiente |
|---|---|---|
| `app.base-conhecimento.carregar-padrao` | `true` | `BASE_CONHECIMENTO_CARREGAR_PADRAO` |
| `app.base-conhecimento.cobertura-minima` | `0.5` | `BASE_CONHECIMENTO_COBERTURA_MINIMA` |
| `app.base-conhecimento.max-trechos` | `3` | `BASE_CONHECIMENTO_MAX_TRECHOS` |

A recuperação de trechos é a etapa "R" do RAG; a geração com modelo de linguagem entrou na US 09 (`RedatorResposta`), mantendo a redação extrativa como fallback.

---

## Continuidade de conversação e memória de sessão (US 03)

Cada conversa ativa mantém sua janela de memória isolada no `ChatMemory` do **Spring AI** (`MessageWindowChatMemory`), persistida no banco via **Spring Data JPA** (`tb_memoria_chat`). Isso permite que a cliente use pronomes ou menções curtas (ex.: *"E qual o prazo disso?"*, *"Como cancelar ele?"*, *"Como faço isso?"*) e a assistente resgate o contexto imediato da sessão sem misturar conversas diferentes e sem especular fora da base oficial.

Conversas `ATIVA` sem interação além do limite configurado são encerradas automaticamente com aviso de sistema, desfecho `NAO_RESOLVIDO`, disparo da pesquisa de satisfação e limpeza da `ChatMemory` — tanto por rotina agendada (`@Scheduled`) quanto imediatamente caso uma nova mensagem chegue após a expiração. Conversas na fila ou em atendimento humano não são interrompidas (US 07).

| Peça | Papel |
|---|---|
| `model/MensagemMemoria` | Registro persistido da janela do `ChatMemory` (`tb_memoria_chat`), indexado por `conversation_id` |
| `service/memoria/JpaChatMemoryRepository` | Implementação de `ChatMemoryRepository` do Spring AI usando `MensagemMemoriaRepository` (Spring Data JPA) |
| `config/ChatMemoryConfig` | Registra `MessageWindowChatMemory` com janela configurável e habilita o agendamento de inatividade |
| `service/memoria/MemoriaConversaService` | Salva interações, extrai o contexto imediato (`ContextoConversa`) e limpa a memória ao encerrar a sessão |
| `service/memoria/SessaoInatividadeService` | Encerra automaticamente conversas `ATIVA` inativas (rotina agendada + verificação imediata no recebimento) |

Endpoint de inspeção de sessão: `GET /api/conversas/{id}/memoria`.

| Propriedade | Padrão | Variável de ambiente |
|---|---|---|
| `app.sessao.memoria.max-mensagens` | `20` | `SESSAO_MEMORIA_MAX_MENSAGENS` |
| `app.sessao.inatividade-minutos` | `30` | `SESSAO_INATIVIDADE_MINUTOS` |
| `app.sessao.verificacao-intervalo-ms` | `60000` | `SESSAO_VERIFICACAO_INTERVALO_MS` |
| `app.sessao.encerramento-automatico.ativo` | `true` | `SESSAO_ENCERRAMENTO_AUTOMATICO_ATIVO` |

---

## Consulta autônoma de informações e status (US 05)

Em conversas `ATIVA`, a assistente permite consultar solicitações por número de protocolo, listar solicitações vinculadas ao cliente e identificar pendências. As respostas apresentam descrição, status atual, data de abertura, última atualização e prazo previsto.

Quando não existem solicitações pendentes, a assistente informa essa situação e orienta a cliente sobre a possibilidade de abertura de um novo protocolo.

As consultas são filtradas pelo identificador do cliente associado à conversa, impedindo que a consulta retorne solicitações pertencentes a outros clientes.

| Peça | Papel |
|---|---|
| `model/Solicitacao` | Entidade persistida em `tb_solicitacoes`, vinculada ao cliente, com protocolo único, status e datas relevantes |
| `model/enums/StatusSolicitacao` | Define os estados possíveis de uma solicitação |
| `repository/SolicitacaoRepository` | Consulta protocolos e solicitações com filtro por cliente |
| `service/SolicitacaoService` | Centraliza as operações de consulta e listagem de solicitações |
| `service/ConsultaSolicitacaoService` | Identifica intenções, recupera protocolos da memória e formata as respostas |
| `service/ConversaService` | Integra as consultas ao fluxo de mensagens e à memória de sessão |
| `config/DevDataSeeder` | Disponibiliza solicitações fictícias para demonstração no perfil `dev` |

### Estados da solicitação

| Status | Descrição | Pendente |
|---|---|---|
| `ABERTA` | Solicitação registrada | Sim |
| `EM_ANALISE` | Solicitação em análise | Sim |
| `EM_ANDAMENTO` | Solicitação em processamento | Sim |
| `RESOLVIDA` | Solicitação concluída | Não |
| `CANCELADA` | Solicitação cancelada | Não |

Solicitações finalizadas não podem ter seu status alterado pelo método de domínio `atualizarStatus()`.

### Exemplos de interação

- "Qual o status do protocolo 1001?"
- "Quais são minhas solicitações?"
- "Tenho solicitações pendentes?"
- "Existem solicitações em aberto?"
- "Qual o status do meu protocolo?"
- "E qual é o prazo dele?"

A continuidade contextual utiliza a memória de sessão da US 03. Quando a última resposta contém um protocolo individual e a nova pergunta representa uma continuação contextual reconhecida, o identificador é recuperado da memória e os dados são consultados novamente no banco, evitando respostas desatualizadas.

O contrato da API permanece inalterado: `POST /api/conversas/{id}/mensagens` devolve a mensagem da cliente, enquanto a resposta `CHATBOT` é registrada no histórico (`GET .../mensagens`).

Perguntas que não são reconhecidas como consultas de solicitações seguem para o assistente da base oficial (US 02). A resposta automatizada permanece suspensa durante a fila e o atendimento humano (US 07).

### Dados de demonstração

O `DevDataSeeder`, no perfil `dev`, disponibiliza os seguintes dados fictícios:

| Cliente | Protocolo | Descrição | Status inicial |
|---|---|---|---|
| Mariana Souza | `1001` | Solicitação de acesso ao sistema | `EM_ANDAMENTO` |
| Mariana Souza | `1002` | Atualização cadastral | `RESOLVIDA` |
| Rafael Lima | `1003` | Recuperação de acesso | `EM_ANALISE` |
| Camila Ferreira | `1004` | Correção de cadastro | `RESOLVIDA` |
| Bruno Alves | — | Sem solicitações cadastradas | — |

As consultas automatizadas devem ser realizadas em conversas ativas associadas aos respectivos clientes.

### Testes automatizados

| Classe | Cobertura | Quantidade |
|---|---|---|
| `SolicitacaoTest` | Validações da entidade e transições de status | 9 |
| `SolicitacaoRepositoryTest` | Persistência, unicidade e filtragem por cliente | 7 |
| `ConsultaSolicitacaoTest` | Integração com a API, isolamento de dados, continuidade contextual e identificação de intenções | 18 |

A US 05 adiciona 34 testes automatizados, executados com H2 em memória.

Para executar a suíte completa:

```powershell
.\mvnw.cmd test
```

Para executar somente os testes da US 05:

```powershell
.\mvnw.cmd "-Dtest=SolicitacaoTest,SolicitacaoRepositoryTest,ConsultaSolicitacaoTest" test
```

### Escopo e limitações

- A implementação utiliza dados fictícios persistidos no banco local, sem integração com sistemas externos via REST.
- A identificação do cliente é simulada pelo vínculo com a conversa. A filtragem por cliente não substitui autenticação e autorização reais.
- São armazenados o status atual e as datas relevantes, sem histórico completo das transições de estado.
- A identificação de intenções utiliza palavras-chave e expressões regulares.
- A recuperação contextual do protocolo depende do formato da última resposta armazenada na memória.
- A validação automatizada foi realizada com H2. A execução integrada com PostgreSQL e frontend ainda precisa ser validada.

---

## Abertura e registro assistido de solicitações (US 06)

O assistente registra a solicitação a partir do relato da cliente e devolve um **protocolo** com prazo previsto. A cliente não informa o próprio cadastro: o cliente é derivado da conversa, no mesmo princípio do `POST` de mensagem que não aceita remetente — a tela não escolhe em nome de quem a solicitação é aberta.

Com a conversa ainda com o assistente (`ATIVA`), a confirmação entra no histórico como mensagem `CHATBOT` começando por `Protocolo: …` e também na memória de sessão (US 03). É esse gancho que permite à consulta da US 05 responder *"e qual o prazo disso?"* logo depois da abertura. Conversa na fila ou em atendimento humano registra a solicitação sem a mensagem do bot (US 07); conversa encerrada responde `409`.

`POST /api/conversas/{id}/solicitacoes`

| Campo | Obrigatório | Regra |
|---|---|---|
| `descricao` | sim | 1 a 1000 caracteres |

Resposta `201`:

```json
{
  "id": 5,
  "protocolo": "2026-00001",
  "status": "ABERTA",
  "abertoEm": "2026-12-09T23:10:00",
  "prazoPrevisto": "2026-12-14T23:10:00",
  "estimativaRetorno": "até 5 dias úteis"
}
```

| Peça | Papel |
|---|---|
| `service/SolicitacaoService#abrir` | Gera o protocolo (`AAAA-NNNNN`, sequencial por ano) e define o prazo previsto |
| `service/ConversaService#registrarSolicitacao` | Deriva o cliente da conversa e grava a confirmação no histórico e na memória |
| `dto/SolicitacaoRegistradaResponse` | Protocolo, status, datas e a estimativa exibida na tela |

| Propriedade | Padrão | Variável de ambiente |
|---|---|---|
| `app.solicitacao.prazo-dias` | `5` | `SOLICITACAO_PRAZO_DIAS` |

> A abertura ainda não tem formulário guiado (*slot filling*) no front: a tela envia o relato que a cliente já escreveu no chat.

---

## Curadoria de conteúdo e parametrização (US 09)

Três capacidades que a curadoria usa sem alterar código Java:

1. **Persona** — nome, papel, tom e instruções do assistente, que viram a mensagem de sistema do modelo.
2. **Documentos oficiais** — criação, edição, revogação e reativação. Não há cache: o índice é reconstruído a cada consulta, então revogar um documento o retira das respostas na hora.
3. **Modelo de linguagem** — `ChatClient`/`ChatModel` do Spring AI apontando para a **Meta Model API** (compatível com a API da OpenAI). Os trechos recuperados entram como contexto do prompt: é a etapa "G" do RAG.

### O interruptor é a presença do `ChatModel`

`spring.ai.model.chat` (padrão `none`) controla a autoconfiguração do Spring AI. Sem modelo, `RedatorResposta.disponivel()` é falso e o assistente segue na **redação extrativa** da US 02 — nenhuma credencial é exigida. Para ligar o LLM:

```bash
SPRING_AI_MODEL_CHAT=openai
MODEL_API_KEY=<chave criada em dev.meta.ai>
```

Se a chamada falhar (chave inválida, 401, timeout), a resposta cai automaticamente na redação extrativa em vez de quebrar a conversa.

| Propriedade | Padrão | Variável de ambiente |
|---|---|---|
| `spring.ai.model.chat` | `none` | `SPRING_AI_MODEL_CHAT` |
| `spring.ai.openai.base-url` | `https://api.meta.ai/v1` | `META_MODEL_API_URL` |
| `spring.ai.openai.api-key` | vazio | `MODEL_API_KEY` |
| `spring.ai.openai.chat.options.model` | `muse-spark-1.3` | `META_MODEL_ID` |
| `spring.ai.openai.chat.options.temperature` | `0.2` | `META_MODEL_TEMPERATURE` |
| `spring.ai.openai.timeout` | `60s` | `META_MODEL_TIMEOUT` |

> A Meta expõe o modelo por um endpoint compatível com a OpenAI, então o starter disso é o `spring-ai-starter-model-openai` — não existe starter específico da Meta.

### Endpoints

| Rota | Efeito |
|---|---|
| `GET /api/persona` | Persona vigente (a padrão não é persistida) |
| `PUT /api/persona` | Grava nome, papel, tom e instruções |
| `GET /api/documentos` | Lista resumida (sem conteúdo) |
| `GET /api/documentos/{id}` | Documento completo |
| `POST /api/documentos` | Cria documento ativo |
| `PUT /api/documentos/{id}` | Atualiza título e conteúdo |
| `POST /api/documentos/{id}/revogar` | Tira o documento das respostas |
| `POST /api/documentos/{id}/reativar` | Devolve o documento à base |

| Peça | Papel |
|---|---|
| `model/PersonaAssistente` | System prompt editável (`tb_persona_assistente`) |
| `service/conhecimento/RedatorResposta` | Monta o prompt e chama o modelo; nunca lança exceção |
| `service/conhecimento/AssistenteService` | Prefere o modelo e cai no extrativo quando não há |
| `service/DocumentoOficialService` | Curadoria dos documentos oficiais |

> A curadoria é API, sem tela: o enunciado pede que gestores atualizem conteúdo sem mexer no código-fonte.

---

## Contextualização e síntese para o atendente (US 08)

Quando o operador assume a conversa, ele não deveria precisar de outra tela para entender quem é a pessoa e o que aconteceu. `GET /api/conversas/{id}/contexto` devolve, numa chamada:

| Bloco | Conteúdo |
|---|---|
| `conversa` | Resumo da conversa da fila (canal, status, datas) |
| `motivoTransferencia` | O que foi informado ao entrar na fila |
| `sintese` | Total de mensagens, primeira mensagem, último instante de interação e trecho da última mensagem da cliente |
| `cliente` | Ficha consolidada: nome, CPF mascarado, e-mail, telefone, desde quando é cliente, totais de conversas e solicitações, últimas 5 conversas e últimas 5 solicitações |

A transcrição completa continua em `GET /api/conversas/{id}/mensagens`, que o painel já pagina — o contexto não duplica o histórico, só o resume.

`conversasAnteriores` é `totalConversas - 1`: a conversa atual não conta como histórico. O CPF nunca sai completo, vem de `Cliente#getCpfMascarado()`.

| Peça | Papel |
|---|---|
| `service/AtendimentoService` | Monta a ficha e a síntese a partir dos repositórios |
| `dto/FichaClienteResponse` | Ficha consolidada do cliente |
| `dto/ContextoAtendimentoResponse` | Conversa + motivo + síntese + ficha |

---

## CORS

O frontend roda em origem separada, então o CORS está configurado para `/api/**`.

| Propriedade | Padrão | Variável de ambiente |
|---|---|---|
| `app.cors.allowed-origins` | `http://localhost:3000,http://localhost:5173,http://localhost:4173` | `CORS_ALLOWED_ORIGINS` |
| `app.cors.allowed-methods` | `GET,POST,PUT,PATCH,DELETE,OPTIONS` | `CORS_ALLOWED_METHODS` |
| `app.cors.allowed-headers` | `Content-Type,Accept,Authorization,X-Trace-Id` | `CORS_ALLOWED_HEADERS` |
| `app.cors.exposed-headers` | `X-Trace-Id` | `CORS_EXPOSED_HEADERS` |
| `app.cors.max-age` | `3600` | `CORS_MAX_AGE` |
| `app.cors.allow-credentials` | `false` | `CORS_ALLOW_CREDENTIALS` |

Em ambientes publicados, defina `CORS_ALLOWED_ORIGINS` com o domínio do frontend — a variável de ambiente sobrescreve o padrão.

---

## Fluxo de trabalho (branches e CI)

**Regra do repositório:** no máximo **duas branches** — a `main` e **uma** branch de trabalho que será mergeada. Não se acumulam branches.

### Rotina

```powershell
# 1. Partir sempre da main atualizada
git checkout main
git pull

# 2. Criar a unica branch de trabalho
git checkout -b feat/minha-tarefa

# 3. Trabalhar, commitar e enviar (o push dispara o pipeline)
git add -A
git commit -m "feat: descreve a mudanca"
git push -u origin feat/minha-tarefa

# 4. Depois do merge, apagar a branch local
git fetch --prune
git checkout main
git pull
git diff main feat/minha-tarefa --stat    # precisa voltar VAZIO
git branch -D feat/minha-tarefa
```

> **Por que `-D` e não `-d`:** o merge é feito com *squash*, então o commit que
> chega na `main` tem outro SHA e o Git não reconhece o ancestral — o `-d` se
> recusa a apagar. Por isso a verificação com `git diff` vem **antes**:
> **diff vazio = o conteúdo já está na `main`**, e o `-D` é seguro. Se o diff
> listar qualquer arquivo, não apague: a branch tem trabalho inédito.

### O que o push dispara

O pipeline roda em qualquer `push` fora da `main` (o workflow escuta `on: push`).

```mermaid
flowchart LR
    A[git push na branch] --> B[CI: Testes]
    B --> C[CI: Build da imagem Docker]
    C -->|verde| D[Cria a PR]
    D --> E[Merge squash na main]
    E --> F[Apaga a branch remota]
    C -->|vermelho| G[PR fica aberta]
```

| Job | Responsabilidade |
|---|---|
| **Testes** | `./mvnw -B verify` com JDK 21 e cache do Maven |
| **Build da imagem Docker** | Build da imagem sem push, com cache do GitHub Actions |
| **Merge na main** (`publicar`) | Cria a PR, faz o merge com squash, apaga a branch de origem e limpa branches remotas já mergeadas |

- CI **verde** → merge automático na `main`. O deploy **não** é automático: o CI constrói a imagem
  sem publicá-la, então a atualização do servidor é feita no host (veja [Deploy](#deploy)).
- CI **vermelho** → a PR permanece aberta e nada chega na `main`.
- O job `publicar` é ignorado quando o push é na própria `main`
  (`if: github.ref_name != 'main'`).

> **Não pede aprovação manual:** o gatilho é o seu `push`, não um evento de PR
> criado pelo bot — por isso nada fica preso em `action_required`.

### Requisito no GitHub

Para que o job `publicar` consiga criar a PR, é preciso habilitar em
**Settings → Actions → General → Workflow permissions**:

- ✅ Read and write permissions
- ✅ Allow GitHub Actions to create and approve pull requests

> O segundo item é obrigatório: sem ele o `gh pr create` falha com
> *"GitHub Actions is not permitted to create or approve pull requests"*.
