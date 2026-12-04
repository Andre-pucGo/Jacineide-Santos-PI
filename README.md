# Sistema de Consulta Cliente-Servidor – Studio Adriana Butatá

Aplicação de consulta de informações baseada na arquitetura **cliente-servidor** com comunicação criptografada via **TLS**, desenvolvida em Java puro para o **Projeto Integrador III-A** do curso de Análise e Desenvolvimento de Sistemas (PUC Goiás).

O sistema foi projetado para atender a uma necessidade real do **Studio Adriana Butatá**, organizando o catálogo de procedimentos, o cálculo automático do sinal de 50%, horários de atendimento, regras de agendamento e canais de contato, além de oferecer um modo interno autenticado para a equipe do estúdio.

---

## Requisitos

- **JDK 17 ou superior** (desenvolvido e testado com **JDK 24**)
- Nenhuma biblioteca externa ou banco de dados é necessário (os dados são mantidos em arquivos `.csv` em UTF-8).

---

## Estrutura do Projeto

```text
studio-adriana-butata-pi/
├── .gitignore                        # Ignora arquivos compilados, logs e chaves privadas
├── README.md                         # Documentação e instruções de execução
├── certs/                            # Certificados TLS gerados via keytool (não versionar .p12)
├── dados/
│   ├── instituicao.csv               # Informações gerais, horários, regras e links oficiais
│   └── procedimentos.csv             # Catálogo de procedimentos, durações, valores e cuidados
├── logs/                             # Logs de auditoria gerados em tempo de execução
├── out/                              # Arquivos .class compilados
└── src/
    ├── cliente/
    │   └── Cliente.java              # Interface CLI com navegação por telas isoladas via SSLSocket
    ├── modelo/
    │   └── Procedimento.java         # Record imutável com cálculo automático do sinal (50%)
    ├── seguranca/
    │   ├── Autenticador.java         # Validação de chave administrativa com hash SHA-256
    │   └── ConfiguracaoTLS.java      # Factory de SSLServerSocket e SSLSocket (TLSv1.3 / TLSv1.2)
    └── servidor/
        ├── AuditoriaLog.java         # Registro de eventos em logs/servidor.log com mascaramento de credenciais
        ├── ProcessadorComandos.java  # Protocolo textual de requisições e respostas
        ├── RepositorioDados.java     # Leitura dos CSVs em UTF-8, buscas normalizadas e estatísticas
        └── Servidor.java             # Servidor multithread (pool fixo), timeout e limite de linha
```

---

## Mecanismos de Segurança Aplicados

- **Confidencialidade e Integridade em trânsito:** comunicação protegida por **TLS 1.3 / TLS 1.2** (`javax.net.ssl`), utilizando *keystore* PKCS12 no servidor (`certs/servidor.p12`) e *truststore* com apenas o certificado público no cliente (`certs/cliente.truststore`).
- **Controle de acesso (Modo Estúdio):** autenticação via comando `AUTH` comparando hashes **SHA-256** em tempo constante (`MessageDigest.isEqual`).
- **Disponibilidade e resiliência:** pool fixo de até 10 conexões simultâneas (`ExecutorService`), *timeout* de inatividade de 60 segundos por cliente e limite máximo de 256 caracteres por requisição.
- **Auditoria e privacidade:** registro de conexões e comandos em `logs/servidor.log`, ocultando automaticamente credenciais (`AUTH [CREDENCIAIS_OCULTADAS]`). Nenhum dado pessoal sensível de clientes é armazenado ou trafegado.

---

## Como Executar

### 1. Gerar os certificados TLS

Na raiz do projeto, execute os comandos abaixo para criar o certificado do servidor e o *truststore* do cliente:

```powershell
keytool -genkeypair -alias studio-server -keyalg RSA -keysize 2048 -storetype PKCS12 -keystore certs\servidor.p12 -validity 365 -storepass studio123 -dname "CN=localhost, OU=ADS, O=Studio Adriana Butata, L=Goiania, ST=GO, C=BR" -ext SAN=dns:localhost,ip:127.0.0.1

keytool -exportcert -alias studio-server -keystore certs\servidor.p12 -storetype PKCS12 -storepass studio123 -file certs\servidor.cer

keytool -importcert -noprompt -alias studio-server -file certs\servidor.cer -keystore certs\cliente.truststore -storetype PKCS12 -storepass cliente123
```

### 2. Compilar o projeto

**Windows (PowerShell):**
```powershell
javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src -Filter *.java).FullName
```

**Linux / macOS:**
```bash
mkdir -p out
javac -encoding UTF-8 -d out $(find src -name "*.java")
```

### 3. Iniciar o Servidor (Terminal 1)

**Windows (PowerShell):**
```powershell
chcp 65001
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
java "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" -cp out servidor.Servidor
```

**Linux / macOS:**
```bash
java -cp out servidor.Servidor
```

### 4. Iniciar o Cliente (Terminal 2)

**Windows (PowerShell):**
```powershell
chcp 65001
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
[Console]::InputEncoding = [System.Text.Encoding]::UTF8
java "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" "-Dstdin.encoding=UTF-8" -cp out cliente.Cliente localhost 5000
```

**Linux / macOS:**
```bash
java -cp out cliente.Cliente localhost 5000
```

---

## Protocolo de Comunicação

Todas as requisições são enviadas em texto UTF-8 (uma linha por comando). Toda resposta inicia com `OK` ou `ERRO <motivo>` e encerra com a linha `FIM`.

| Comando | Descrição |
| :--- | :--- |
| `LISTAR` | Lista todos os procedimentos ativos (`id \| categoria \| procedimento \| valor`) |
| `CATEGORIAS` | Lista as categorias disponíveis no catálogo |
| `BUSCAR <termo>` | Pesquisa procedimentos por nome, categoria ou cuidados (ignora acentos) |
| `DETALHAR <id>` | Exibe detalhes completos, cálculo do sinal (50%) e link do Fresha |
| `HORARIOS` | Exibe os horários de atendimento do estúdio |
| `POLITICAS` | Exibe regras de sinal, desmarcação, WhatsApp e link de agendamento |
| `AUTH <chave>` | Autentica a equipe interna no Modo Estúdio |
| `RECARREGAR` | Recarrega os arquivos CSV sem reiniciar o servidor *(requer `AUTH`)* |
| `ESTATISTICAS` | Exibe os procedimentos mais consultados na sessão *(requer `AUTH`)* |
| `AJUDA` | Lista os comandos suportados pelo servidor |
| `SAIR` | Encerra a conexão com segurança |

---

## Variáveis de Ambiente (Opcional)

Para alterar as credenciais padrão sem modificar o código-fonte, defina as variáveis antes de iniciar a aplicação:

| Variável | Descrição | Valor Padrão |
| :--- | :--- | :--- |
| `STUDIO_KEYSTORE_PASS` | Senha do arquivo `certs/servidor.p12` | `studio123` |
| `STUDIO_TRUSTSTORE_PASS` | Senha do arquivo `certs/cliente.truststore` | `cliente123` |
| `STUDIO_ADMIN_KEY` | Chave de acesso ao Modo Estúdio (`AUTH`) | `studio2026` |