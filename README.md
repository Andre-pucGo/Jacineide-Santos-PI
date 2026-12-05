# Sistema Seguro de Agendamento — Jacineide Santos Aconchego & Beleza

Aplicação **cliente-servidor** em Java puro com comunicação criptografada via **TLS 1.3**, desenvolvida para o **Projeto Integrador III-A** do curso de **Análise e Desenvolvimento de Sistemas (PUC Goiás)**.

O sistema atende às necessidades reais do salão **Jacineide Santos Aconchego & Beleza** (manicure, pedicure e cabelo), permitindo que clientes consultem serviços e horários livres e enviem solicitações de agendamento (`PENDENTE`), enquanto a responsável acessa uma área restrita para confirmar ou recusar pedidos, bloquear automaticamente conflitos na agenda e gerar o link de confirmação no WhatsApp (`wa.me`).

**Autores:** André Felipe Rodrigues Santos e Suse Barbosa Castilho

---

## Arquitetura e Estrutura do Projeto

```text
.
├── dados/
│   ├── instituicao.csv      # Dados cadastrais, endereço, contatos e expediente do salão
│   ├── servicos.csv         # Catálogo de serviços, durações (min) e valores
│   └── agendamentos.csv     # Registro de pedidos (PENDENTE, CONFIRMADO, RECUSADO)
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