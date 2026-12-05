# Sistema Seguro de Agendamento — Jacineide Santos Aconchego & Beleza

Aplicação **cliente-servidor** desenvolvida em **Java puro (sem frameworks externos)** com comunicação criptografada via **TLS 1.3**, criada para o **Projeto Integrador III-A** do curso de **Análise e Desenvolvimento de Sistemas (PUC Goiás)**.

O sistema foi projetado para a rotina real do salão **Jacineide Santos Aconchego & Beleza** (manicure, pedicure e cabelo — Goiânia/GO), resolvendo a desorganização de pedidos manuais e evitando marcações duplicadas no mesmo horário.

* **Instituição parceira:** Jacineide Santos Aconchego & Beleza (CNPJ `20.832.322/0001-04`)
* **Representante:** Jacineide de Jesus dos Santos
* **Autores:** André Felipe Rodrigues Santos e Suse Barbosa Castilho

---

## Sumário

1. [Visão Geral e Fluxo de Negócio](#1-visão-geral-e-fluxo-de-negócio)
2. [Arquitetura e Responsabilidade das Classes](#2-arquitetura-e-responsabilidade-das-classes)
3. [Protocolo de Comunicação Cliente-Servidor](#3-protocolo-de-comunicação-cliente-servidor)
4. [Persistência de Dados (Esquema CSV)](#4-persistência-de-dados-esquema-csv)
5. [Controles de Segurança e Privacidade (LGPD)](#5-controles-de-segurança-e-privacidade-lgpd)
6. [Pré-requisitos e Configuração TLS](#6-pré-requisitos-e-configuração-tls)
7. [Compilação, Variáveis de Ambiente e Execução](#7-compilação-variáveis-de-ambiente-e-execução)
8. [Roteiro de Testes e Validação](#8-roteiro-de-testes-e-validação)

---

## 1. Visão Geral e Fluxo de Negócio

O sistema separa a operação em **dois perfis de uso** dentro da mesma conexão segura:

### Fluxo da Cliente (Acesso Público)
1. **Consulta de serviços:** exibe catálogo ativo com categoria, duração em minutos e valor em reais (`BigDecimal`).
2. **Consulta de horários livres:** calcula automaticamente os horários disponíveis para uma data e um serviço específicos, considerando o expediente (`hora_abertura` até `hora_fechamento`), a grade configurável (`intervalo_min`, padrão 30 min) e a duração total do procedimento.
3. **Solicitação de agendamento:** registra o pedido com protocolo sequencial e status inicial **`PENDENTE`** (não bloqueia a agenda até a validação do salão).
4. **Informações do salão:** exibe endereço, horário de atendimento, WhatsApp e Instagram oficiais.

### Fluxo da Área da Jacineide (Acesso Restrito via `AUTH`)
1. **Gestão de pedidos pendentes:** lista todas as solicitações com status `PENDENTE` ordenadas por data e horário.
2. **Agenda do dia:** exibe todos os registros de uma data específica (ou do dia atual por padrão).
3. **Confirmação com bloqueio de conflito:** altera o status para **`CONFIRMADO`**, bloqueando automaticamente o intervalo `[hora_inicio, hora_fim)` contra novos agendamentos ou confirmações sobrepostas.
4. **Geração automática de link WhatsApp (`wa.me`):** ao confirmar um pedido, o servidor formata o telefone com DDI `55`, codifica a mensagem em UTF-8 (`URLEncoder`) e devolve um link pronto (`https://wa.me/55...`) com nome da cliente, data, horário, serviço e endereço do salão.
5. **Recusa e recarga em tempo real:** permite marcar pedidos como **`RECUSADO`** (mantendo histórico sem bloquear horário) e recarregar alterações feitas nos arquivos CSV sem reiniciar o servidor (`RECARREGAR`).

### Ciclo de Vida do Agendamento

```text
Cliente solicita (AGENDAR) ──► [ PENDENTE ]
                                    │
          ┌─────────────────────────┴─────────────────────────┐
          ▼                                                   ▼
  Jacineide confirma (CONFIRMAR)                      Jacineide recusa (RECUSAR)
          │                                                   │
          ▼                                                   ▼
   [ CONFIRMADO ]                                        [ RECUSADO ]
  • Bloqueia intervalo na agenda                       • Não bloqueia horários
  • Gera link [https://wa.me/](https://wa.me/)...                        • Mantido para histórico
```

---

## 2. Arquitetura e Responsabilidade das Classes

O projeto é organizado em 4 pacotes, separando modelo de domínio, camada de segurança, núcleo servidor e interface cliente:

```text
.
├── dados/
│   ├── instituicao.csv      # Dados cadastrais, expediente e grade de horários
│   ├── servicos.csv         # Catálogo de serviços, durações e preços
│   └── agendamentos.csv     # Persistência dos agendamentos e seus status
├── src/
│   ├── modelo/
│   │   ├── Servico.java
│   │   └── Agendamento.java
│   ├── seguranca/
│   │   ├── ConfiguracaoTLS.java
│   │   └── Autenticador.java
│   ├── servidor/
│   │   ├── AuditoriaLog.java
│   │   ├── RepositorioDados.java
│   │   ├── ProcessadorComandos.java
│   │   └── Servidor.java
│   └── cliente/
│       └── Cliente.java
├── .gitignore
└── README.md
```

| Pacote | Classe | Responsabilidade técnica |
| :--- | :--- | :--- |
| `modelo` | `Servico` | `record` imutável que representa um serviço ativo, com preço em `BigDecimal` (evita erro de arredondamento de ponto flutuante) e duração em minutos. |
| `modelo` | `Agendamento` | `record` imutável de agendamento. Implementa detecção matemática de sobreposição de horários (`conflitaCom`), transição imutável de status (`comStatus`) e serialização para CSV (`paraLinhaCsv`). |
| `seguranca` | `ConfiguracaoTLS` | Configura o contexto JSSE (`SSLContext`) para `SSLServerSocket` (usando *keystore* PKCS12 privado) e `SSLSocket` (usando *truststore* PKCS12 público), restringindo a comunicação a protocolos TLS modernos. |
| `seguranca` | `Autenticador` | Gera e compara o hash criptográfico **SHA-256** da senha administrativa utilizando `MessageDigest.isEqual` (comparação em tempo constante). |
| `servidor` | `Servidor` | Sobe o servidor TLS na porta configurada, gerencia conexões simultâneas com *thread pool* fixo (`10` threads), aplica *timeout* de ociosidade e lê requisições com limite rígido de caracteres (`lerLinhaLimitada`). |
| `servidor` | `ProcessadorComandos` | Interpreta os comandos do protocolo textual, mantém o estado de autenticação individual por conexão, valida datas/horas/IDs e formata respostas padronizadas (`OK`/`ERRO` + `FIM`). |
| `servidor` | `RepositorioDados` | Carrega e persiste os CSVs em UTF-8, garante segurança em acesso concorrente (`synchronized` para escrita/agenda e `volatile` para leitura de catálogo), calcula horários livres, impede conflitos, sanitiza entradas e gera URLs `wa.me`. |
| `servidor` | `AuditoriaLog` | Grava eventos de conexão, execução e erro em `logs/servidor.log` e no console, com mascaramento automático de credenciais do comando `AUTH`. |
| `cliente` | `Cliente` | Interface de console interativa em telas isoladas (com limpeza de tela e retorno padronizado na opção `0`), encadeando o fluxo da cliente e o painel restrito da Jacineide. |

*