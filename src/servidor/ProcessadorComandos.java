package servidor;

import modelo.Agendamento;
import modelo.Servico;
import seguranca.Autenticador;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

public final class ProcessadorComandos {
    private static final Locale LOCALE_BR = Locale.of("pt", "BR");
    private static final DateTimeFormatter FMT_DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FMT_HORA_FLEX = DateTimeFormatter.ofPattern("H:mm");

    private final RepositorioDados repositorio;
    private final Autenticador autenticador;
    private boolean autenticado = false;

    public ProcessadorComandos(RepositorioDados repositorio, Autenticador autenticador) {
        this.repositorio = repositorio;
        this.autenticador = autenticador;
    }

    public String processar(String linhaBruta) {
        if (linhaBruta == null || linhaBruta.isBlank()) {
            return erro("Comando vazio. Use AJUDA para ver as opções.");
        }

        String[] partes = linhaBruta.trim().split("\\s+", 2);
        String comando = partes[0].toUpperCase(Locale.ROOT);
        String argumento = partes.length > 1 ? partes[1].trim() : "";

        return switch (comando) {
            case "SERVICOS" -> listarServicos();
            case "INFO" -> informacoesSalao();
            case "LIVRES" -> horariosLivres(argumento);
            case "AGENDAR" -> solicitarAgendamento(argumento);
            case "AUTH" -> autenticar(argumento);
            case "PENDENTES" -> listarPendentes();
            case "AGENDA" -> agendaDia(argumento);
            case "CONFIRMAR" -> confirmar(argumento);
            case "RECUSAR" -> recusar(argumento);
            case "RECARREGAR" -> recarregar();
            case "AJUDA" -> ajuda();
            case "SAIR" -> ok("Conexão encerrada. Obrigado por usar o sistema do "
                    + repositorio.obterDadoInstituicao("nome") + "!");
            default -> erro("Comando desconhecido. Use AJUDA para consultar os comandos disponíveis.");
        };
    }

    private String listarServicos() {
        List<Servico> lista = repositorio.listarServicos();
        if (lista.isEmpty()) {
            return ok("Nenhum serviço cadastrado no momento.");
        }
        StringBuilder sb = new StringBuilder();
        sb.append("ID | Categoria | Serviço | Duração | Valor\n");
        sb.append("--------------------------------------------------------------------\n");
        for (Servico s : lista) {
            sb.append(String.format("%d | %s | %s | %d min | %s%n",
                    s.id(), s.categoria(), s.nome(), s.duracaoMin(), formatarMoeda(s.valor())));
        }
        return ok(sb.toString().trim());
    }

    private String informacoesSalao() {
        String texto = String.format("""
                %s
                - Representante : %s
                - Horário       : %s
                - Endereço      : %s
                - WhatsApp      : %s
                - Instagram     : %s""",
                repositorio.obterDadoInstituicao("nome"),
                repositorio.obterDadoInstituicao("representante"),
                repositorio.obterDadoInstituicao("horario_texto"),
                repositorio.obterDadoInstituicao("endereco"),
                repositorio.obterDadoInstituicao("telefone_whatsapp"),
                repositorio.obterDadoInstituicao("instagram"));
        return ok(texto);
    }

    private String horariosLivres(String argumento) {
        String[] partes = argumento.split("\\s+");
        if (partes.length < 2) {
            return erro("Informe a data e o ID do serviço. Exemplo: LIVRES 05/12/2026 1");
        }
        try {
            LocalDate data = parsearData(partes[0]);
            int servicoId = Integer.parseInt(partes[1]);

            Servico servico = repositorio.buscarServicoPorId(servicoId)
                    .orElseThrow(() -> new IllegalArgumentException("Serviço não encontrado para o ID " + servicoId));

            List<LocalTime> livres = repositorio.calcularHorariosLivres(data, servicoId);
            if (livres.isEmpty()) {
                return ok("Não há horários livres para " + servico.nome() + " em " + data.format(FMT_DATA_BR) + ".");
            }

            StringBuilder sb = new StringBuilder();
            sb.append(String.format("Horários livres em %s para %s (%d min - %s):%n",
                    data.format(FMT_DATA_BR), servico.nome(), servico.duracaoMin(), formatarMoeda(servico.valor())));
            for (int i = 0; i < livres.size(); i++) {
                sb.append(livres.get(i).format(FMT_HORA));
                if (i < livres.size() - 1) {
                    sb.append((i + 1) % 6 == 0 ? "\n" : "  |  ");
                }
            }
            return ok(sb.toString().trim());
        } catch (DateTimeParseException e) {
            return erro("Data inválida. Use o formato DD/MM/AAAA (ex.: 05/12/2026).");
        } catch (NumberFormatException e) {
            return erro("ID do serviço inválido. Informe um número inteiro.");
        } catch (IllegalArgumentException e) {
            return erro(e.getMessage());
        }
    }

    private String solicitarAgendamento(String argumento) {
        String[] campos = argumento.split("\\|", -1);
        if (campos.length < 5) {
            return erro("Formato inválido. Use: AGENDAR DD/MM/AAAA|HH:MM|id_servico|nome|whatsapp");
        }
        try {
            LocalDate data = parsearData(campos[0].trim());
            LocalTime hora = LocalTime.parse(campos[1].trim(), FMT_HORA_FLEX);
            int servicoId = Integer.parseInt(campos[2].trim());
            String nome = campos[3].trim();
            String telefone = campos[4].trim();

            Agendamento criado = repositorio.solicitarAgendamento(data, hora, servicoId, nome, telefone);
            String texto = String.format("""
                    Pedido de agendamento registrado com sucesso!
                    - Protocolo : #%d
                    - Status    : %s (aguardando confirmação do salão)
                    - Data/Hora : %s das %s às %s
                    - Serviço   : %s
                    - Cliente   : %s (%s)""",
                    criado.id(),
                    criado.status(),
                    criado.data().format(FMT_DATA_BR),
                    criado.horaInicio().format(FMT_HORA),
                    criado.horaFim().format(FMT_HORA),
                    criado.servicoNome(),
                    criado.clienteNome(),
                    criado.clienteTelefone());
            return ok(texto);
        } catch (DateTimeParseException e) {
            return erro("Data ou horário inválido. Use DD/MM/AAAA e HH:MM (ex.: 05/12/2026 e 09:00).");
        } catch (NumberFormatException e) {
            return erro("ID do serviço inválido.");
        } catch (IllegalArgumentException e) {
            return erro(e.getMessage());
        } catch (IOException e) {
            return erro("Falha ao gravar o agendamento no arquivo.");
        }
    }

    private String autenticar(String chave) {
        if (autenticador.validar(chave)) {
            this.autenticado = true;
            return ok("Área da Jacineide autenticada. Comandos liberados: PENDENTES, AGENDA, CONFIRMAR, RECUSAR e RECARREGAR.");
        }
        return erro("Senha de acesso inválida.");
    }

    private String listarPendentes() {
        if (!autenticado) {
            return erro("Acesso negado. Autentique-se com AUTH <senha> primeiro.");
        }
        List<Agendamento> lista = repositorio.listarPendentes();
        if (lista.isEmpty()) {
            return ok("Nenhum pedido pendente no momento.");
        }
        return ok(formatarListaAgendamentos("Pedidos pendentes de confirmação:", lista));
    }

    private String agendaDia(String argumento) {
        if (!autenticado) {
            return erro("Acesso negado. Autentique-se com AUTH <senha> primeiro.");
        }
        try {
            LocalDate data = argumento.isBlank() ? LocalDate.now() : parsearData(argumento);
            List<Agendamento> lista = repositorio.listarAgendaDia(data);
            if (lista.isEmpty()) {
                return ok("Nenhum agendamento registrado para " + data.format(FMT_DATA_BR) + ".");
            }
            return ok(formatarListaAgendamentos("Agenda do dia " + data.format(FMT_DATA_BR) + ":", lista));
        } catch (DateTimeParseException e) {
            return erro("Data inválida. Use DD/MM/AAAA (ex.: 05/12/2026).");
        }
    }

    private String confirmar(String argumento) {
        if (!autenticado) {
            return erro("Acesso negado. Autentique-se com AUTH <senha> primeiro.");
        }
        try {
            int id = Integer.parseInt(argumento.trim());
            Agendamento confirmado = repositorio.confirmarAgendamento(id);
            String linkWhatsApp = repositorio.gerarLinkWhatsAppConfirmacao(confirmado);

            String texto = String.format("""
                    Agendamento #%d CONFIRMADO (horário bloqueado na agenda)!
                    - Data/Hora : %s das %s às %s
                    - Serviço   : %s
                    - Cliente   : %s (%s)
                    - Link WhatsApp para enviar à cliente:
                    %s""",
                    confirmado.id(),
                    confirmado.data().format(FMT_DATA_BR),
                    confirmado.horaInicio().format(FMT_HORA),
                    confirmado.horaFim().format(FMT_HORA),
                    confirmado.servicoNome(),
                    confirmado.clienteNome(),
                    confirmado.clienteTelefone(),
                    linkWhatsApp);
            return ok(texto);
        } catch (NumberFormatException e) {
            return erro("Informe um ID numérico válido. Exemplo: CONFIRMAR 1");
        } catch (IllegalArgumentException e) {
            return erro(e.getMessage());
        } catch (IOException e) {
            return erro("Falha ao atualizar o arquivo de agendamentos.");
        }
    }

    private String recusar(String argumento) {
        if (!autenticado) {
            return erro("Acesso negado. Autentique-se com AUTH <senha> primeiro.");
        }
        try {
            int id = Integer.parseInt(argumento.trim());
            Agendamento recusado = repositorio.recusarAgendamento(id);
            return ok(String.format("Agendamento #%d (%s - %s às %s) marcado como RECUSADO.",
                    recusado.id(),
                    recusado.clienteNome(),
                    recusado.data().format(FMT_DATA_BR),
                    recusado.horaInicio().format(FMT_HORA)));
        } catch (NumberFormatException e) {
            return erro("Informe um ID numérico válido. Exemplo: RECUSAR 1");
        } catch (IllegalArgumentException e) {
            return erro(e.getMessage());
        } catch (IOException e) {
            return erro("Falha ao atualizar o arquivo de agendamentos.");
        }
    }

    private String recarregar() {
        if (!autenticado) {
            return erro("Acesso negado. Autentique-se com AUTH <senha> primeiro.");
        }
        try {
            repositorio.recarregar();
            return ok("Dados recarregados com sucesso (" + repositorio.listarServicos().size() + " serviços ativos).");
        } catch (IOException e) {
            return erro("Falha ao ler arquivos CSV.");
        }
    }

    private String ajuda() {
        String texto = """
                Comandos disponíveis:
                SERVICOS                                         - Lista serviços, durações e valores
                INFO                                             - Exibe dados, endereço e contatos do salão
                LIVRES <DD/MM/AAAA> <id_servico>                 - Consulta horários livres no dia
                AGENDAR <DD/MM/AAAA>|<HH:MM>|<id>|<nome>|<tel>   - Solicita agendamento (status PENDENTE)
                AUTH <senha>                                     - Acessa a Área da Jacineide
                PENDENTES                                        - Lista pedidos pendentes (requer AUTH)
                AGENDA <DD/MM/AAAA>                              - Exibe a agenda do dia (requer AUTH)
                CONFIRMAR <id>                                   - Confirma pedido e gera link wa.me (requer AUTH)
                RECUSAR <id>                                     - Recusa pedido (requer AUTH)
                RECARREGAR                                       - Recarrega os arquivos CSV (requer AUTH)
                SAIR                                             - Encerra a conexão""";
        return ok(texto);
    }

    private static String formatarListaAgendamentos(String titulo, List<Agendamento> lista) {
        StringBuilder sb = new StringBuilder(titulo).append("\n");
        sb.append("ID | Data | Horário | Status | Serviço | Cliente | WhatsApp\n");
        sb.append("--------------------------------------------------------------------------------\n");
        for (Agendamento a : lista) {
            sb.append(String.format("#%d | %s | %s-%s | %s | %s | %s | %s%n",
                    a.id(),
                    a.data().format(FMT_DATA_BR),
                    a.horaInicio().format(FMT_HORA),
                    a.horaFim().format(FMT_HORA),
                    a.status(),
                    a.servicoNome(),
                    a.clienteNome(),
                    a.clienteTelefone()));
        }
        return sb.toString().trim();
    }

    private static LocalDate parsearData(String texto) {
        String limpa = texto.trim();
        if (limpa.contains("/")) {
            return LocalDate.parse(limpa, FMT_DATA_BR);
        }
        return LocalDate.parse(limpa);
    }

    private static String formatarMoeda(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(LOCALE_BR).format(valor);
    }

    private static String ok(String corpo) {
        return "OK\n" + corpo + "\nFIM\n";
    }

    private static String erro(String motivo) {
        return "ERRO " + motivo + "\nFIM\n";
    }
}