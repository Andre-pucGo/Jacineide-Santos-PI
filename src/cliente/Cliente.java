package cliente;

import seguranca.ConfiguracaoTLS;

import javax.net.ssl.SSLSocket;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public final class Cliente {
    private static final String CAMINHO_TRUSTSTORE = "certs/cliente.truststore";
    private static final String SENHA_TRUSTSTORE = System.getenv().getOrDefault("STUDIO_TRUSTSTORE_PASS", "cliente123");

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int porta = args.length > 1 ? Integer.parseInt(args[1]) : 5000;

        try (SSLSocket socket = ConfiguracaoTLS.criarClienteTLS(
                host, porta, CAMINHO_TRUSTSTORE, SENHA_TRUSTSTORE.toCharArray());
             BufferedReader entrada = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter saida = new BufferedWriter(
                     new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
             Scanner teclado = new Scanner(System.in, StandardCharsets.UTF_8)) {

            String protocolo = socket.getSession().getProtocol();
            boolean executando = true;

            while (executando) {
                limparTela();
                exibirCabecalho(protocolo);
                exibirMenuPrincipal();
                System.out.print("Escolha uma opção: ");
                if (!teclado.hasNextLine()) {
                    break;
                }
                String opcao = teclado.nextLine().trim();

                switch (opcao) {
                    case "1" -> telaServicos(teclado, saida, entrada);
                    case "2" -> telaHorariosLivres(teclado, saida, entrada, null);
                    case "3" -> telaSolicitarAgendamento(teclado, saida, entrada, null, null);
                    case "4" -> telaSimples("INFORMAÇÕES E CONTATOS", "INFO", teclado, saida, entrada);
                    case "5" -> telaAreaJacineide(teclado, saida, entrada);
                    case "0" -> {
                        limparTela();
                        executarComando("SAIR", saida, entrada);
                        executando = false;
                    }
                    default -> {
                        limparTela();
                        System.out.println("Opção inválida. Digite um número de 0 a 5.");
                        aguardarVoltar(teclado, "Voltar ao menu principal");
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Não foi possível conectar ao servidor seguro: " + e.getMessage());
        }
    }

    private static void telaServicos(Scanner teclado, BufferedWriter saida, BufferedReader entrada) throws IOException {
        while (true) {
            limparTela();
            System.out.println(">>> SERVIÇOS E VALORES <<<");
            executarComando("SERVICOS", saida, entrada);
            System.out.println("1. Consultar horários livres para um serviço");
            System.out.println("0. Voltar ao menu principal");
            System.out.print("Escolha uma opção: ");
            if (!teclado.hasNextLine()) {
                return;
            }
            String op = teclado.nextLine().trim();

            if (op.equals("0")) {
                return;
            } else if (op.equals("1")) {
                System.out.print("Digite o ID do serviço: ");
                if (!teclado.hasNextLine()) {
                    return;
                }
                String servicoId = teclado.nextLine().trim();
                telaHorariosLivres(teclado, saida, entrada, servicoId);
                return;
            }
        }
    }

    private static void telaHorariosLivres(
            Scanner teclado,
            BufferedWriter saida,
            BufferedReader entrada,
            String servicoIdInicial
    ) throws IOException {
        String servicoId = servicoIdInicial;

        while (true) {
            limparTela();
            System.out.println(">>> CONSULTAR HORÁRIOS LIVRES <<<");

            if (servicoId == null || servicoId.isBlank()) {
                executarComando("SERVICOS", saida, entrada);
                System.out.print("Informe o ID do serviço (ou 0 para voltar): ");
                if (!teclado.hasNextLine()) {
                    return;
                }
                servicoId = teclado.nextLine().trim();
                if (servicoId.equals("0")) {
                    return;
                }
            }

            System.out.print("Informe a data no formato DD/MM/AAAA (ou 0 para voltar): ");
            if (!teclado.hasNextLine()) {
                return;
            }
            String data = teclado.nextLine().trim();
            if (data.equals("0")) {
                return;
            }

            limparTela();
            System.out.println(">>> HORÁRIOS LIVRES <<<");
            boolean ok = executarComando("LIVRES " + data + " " + servicoId, saida, entrada);

            while (true) {
                if (ok) {
                    System.out.println("1. Solicitar agendamento nesta data");
                }
                System.out.println("2. Nova consulta de horários");
                System.out.println("0. Voltar ao menu principal");
                System.out.print("Escolha uma opção: ");
                if (!teclado.hasNextLine()) {
                    return;
                }
                String op = teclado.nextLine().trim();

                if (op.equals("0")) {
                    return;
                } else if (ok && op.equals("1")) {
                    telaSolicitarAgendamento(teclado, saida, entrada, data, servicoId);
                    return;
                } else if (op.equals("2")) {
                    servicoId = null;
                    break;
                }
            }
        }
    }

    private static void telaSolicitarAgendamento(
            Scanner teclado,
            BufferedWriter saida,
            BufferedReader entrada,
            String dataPre,
            String servicoIdPre
    ) throws IOException {
        limparTela();
        System.out.println(">>> SOLICITAR AGENDAMENTO <<<");

        String servicoId = servicoIdPre;
        if (servicoId == null || servicoId.isBlank()) {
            executarComando("SERVICOS", saida, entrada);
            System.out.print("ID do serviço (ou 0 para cancelar): ");
            if (!teclado.hasNextLine()) {
                return;
            }
            servicoId = teclado.nextLine().trim();
            if (servicoId.equals("0")) {
                return;
            }
        } else {
            System.out.println("Serviço selecionado: ID " + servicoId);
        }

        String data = dataPre;
        if (data == null || data.isBlank()) {
            System.out.print("Data desejada (DD/MM/AAAA): ");
            if (!teclado.hasNextLine()) {
                return;
            }
            data = teclado.nextLine().trim();
        } else {
            System.out.println("Data selecionada: " + data);
        }

        System.out.print("Horário desejado (HH:MM, ex.: 09:00): ");
        if (!teclado.hasNextLine()) {
            return;
        }
        String hora = teclado.nextLine().trim();

        System.out.print("Nome da cliente: ");
        if (!teclado.hasNextLine()) {
            return;
        }
        String nome = teclado.nextLine().trim();

        System.out.print("WhatsApp com DDD (ex.: 62991869230): ");
        if (!teclado.hasNextLine()) {
            return;
        }
        String telefone = teclado.nextLine().trim();

        String comando = String.format("AGENDAR %s|%s|%s|%s|%s", data, hora, servicoId, nome, telefone);

        limparTela();
        System.out.println(">>> PROTOCOLO DO PEDIDO <<<");
        executarComando(comando, saida, entrada);
        aguardarVoltar(teclado, "Voltar ao menu principal");
    }

    private static void telaAreaJacineide(Scanner teclado, BufferedWriter saida, BufferedReader entrada) throws IOException {
        limparTela();
        System.out.println(">>> ÁREA DA JACINEIDE (ACESSO RESTRITO) <<<");
        System.out.print("Informe a senha de acesso (ou 0 para voltar): ");
        if (!teclado.hasNextLine()) {
            return;
        }
        String senha = teclado.nextLine().trim();
        if (senha.equals("0")) {
            return;
        }

        limparTela();
        boolean autenticado = executarComando("AUTH " + senha, saida, entrada);
        if (!autenticado) {
            aguardarVoltar(teclado, "Voltar ao menu principal");
            return;
        }

        while (true) {
            limparTela();
            System.out.println("""
                    --------------- ÁREA DA JACINEIDE ---------------
                    1. Ver pedidos pendentes (confirmar ou recusar)
                    2. Consultar agenda do dia
                    3. Confirmar pedido por ID (gera link WhatsApp)
                    4. Recusar pedido por ID
                    5. Recarregar dados dos arquivos CSV
                    0. Voltar ao menu principal
                    -------------------------------------------------""");
            System.out.print("Escolha uma opção: ");
            if (!teclado.hasNextLine()) {
                return;
            }
            String op = teclado.nextLine().trim();

            switch (op) {
                case "1" -> telaPedidosPendentes(teclado, saida, entrada);
                case "2" -> {
                    limparTela();
                    System.out.println(">>> AGENDA DO DIA <<<");
                    System.out.print("Informe a data (DD/MM/AAAA) ou pressione ENTER para hoje: ");
                    if (!teclado.hasNextLine()) {
                        return;
                    }
                    String data = teclado.nextLine().trim();
                    limparTela();
                    System.out.println(">>> AGENDA DO DIA <<<");
                    executarComando(data.isEmpty() ? "AGENDA" : "AGENDA " + data, saida, entrada);
                    aguardarVoltar(teclado, "Voltar à Área da Jacineide");
                }
                case "3" -> executarAcaoAgendamento("CONFIRMAR", "CONFIRMAR PEDIDO", teclado, saida, entrada);
                case "4" -> executarAcaoAgendamento("RECUSAR", "RECUSAR PEDIDO", teclado, saida, entrada);
                case "5" -> {
                    limparTela();
                    System.out.println(">>> RECARREGAR DADOS <<<");
                    executarComando("RECARREGAR", saida, entrada);
                    aguardarVoltar(teclado, "Voltar à Área da Jacineide");
                }
                case "0" -> {
                    return;
                }
                default -> {
                    limparTela();
                    System.out.println("Opção inválida.");
                    aguardarVoltar(teclado, "Voltar à Área da Jacineide");
                }
            }
        }
    }

    private static void telaPedidosPendentes(Scanner teclado, BufferedWriter saida, BufferedReader entrada) throws IOException {
        while (true) {
            limparTela();
            System.out.println(">>> PEDIDOS PENDENTES <<<");
            executarComando("PENDENTES", saida, entrada);
            System.out.println("1. Confirmar um pedido (por ID)");
            System.out.println("2. Recusar um pedido (por ID)");
            System.out.println("0. Voltar à Área da Jacineide");
            System.out.print("Escolha uma opção: ");
            if (!teclado.hasNextLine()) {
                return;
            }
            String op = teclado.nextLine().trim();

            if (op.equals("0")) {
                return;
            } else if (op.equals("1")) {
                executarAcaoAgendamento("CONFIRMAR", "CONFIRMAR PEDIDO", teclado, saida, entrada);
            } else if (op.equals("2")) {
                executarAcaoAgendamento("RECUSAR", "RECUSAR PEDIDO", teclado, saida, entrada);
            }
        }
    }

    private static void executarAcaoAgendamento(
            String comandoBase,
            String titulo,
            Scanner teclado,
            BufferedWriter saida,
            BufferedReader entrada
    ) throws IOException {
        System.out.print("Digite o ID do agendamento (ou 0 para cancelar): ");
        if (!teclado.hasNextLine()) {
            return;
        }
        String id = teclado.nextLine().trim();
        if (id.equals("0")) {
            return;
        }

        limparTela();
        System.out.println(">>> " + titulo + " <<<");
        executarComando(comandoBase + " " + id, saida, entrada);
        aguardarVoltar(teclado, "Voltar");
    }

    private static void telaSimples(
            String titulo,
            String comando,
            Scanner teclado,
            BufferedWriter saida,
            BufferedReader entrada
    ) throws IOException {
        limparTela();
        System.out.println(">>> " + titulo + " <<<");
        executarComando(comando, saida, entrada);
        aguardarVoltar(teclado, "Voltar ao menu principal");
    }

    private static void exibirCabecalho(String protocolo) {
        System.out.println("============================================================");
        System.out.println("   Jacineide Santos Aconchego & Beleza");
        System.out.println("   Conexão protegida via " + protocolo);
        System.out.println("============================================================");
    }

    private static void exibirMenuPrincipal() {
        System.out.println("""
                -------------------- MENU PRINCIPAL --------------------
                1. Consultar serviços, durações e valores
                2. Consultar horários livres
                3. Solicitar agendamento
                4. Informações, endereço e contatos do salão
                5. Área da Jacineide (acesso restrito)
                0. Sair
                --------------------------------------------------------""");
    }

    private static boolean executarComando(String comando, BufferedWriter saida, BufferedReader entrada) throws IOException {
        saida.write(comando + "\n");
        saida.flush();

        String status = entrada.readLine();
        if (status == null) {
            throw new IOException("Conexão encerrada pelo servidor.");
        }

        System.out.println("============================================================");
        boolean sucesso = status.startsWith("OK");
        if (!sucesso) {
            System.out.println("[AVISO] " + status.replaceFirst("^ERRO\\s*", ""));
        }

        String linha;
        while ((linha = entrada.readLine()) != null && !linha.equals("FIM")) {
            System.out.println(linha);
        }
        System.out.println("============================================================");
        return sucesso;
    }

    private static void aguardarVoltar(Scanner teclado, String rotulo) {
        while (true) {
            System.out.println("0. " + rotulo);
            System.out.print("Escolha uma opção: ");
            if (!teclado.hasNextLine()) {
                return;
            }
            if (teclado.nextLine().trim().equals("0")) {
                return;
            }
            System.out.println("Digite 0 para continuar.");
        }
    }

    private static void limparTela() {
        try {
            if (System.getProperty("os.name").toLowerCase().contains("win")) {
                new ProcessBuilder("cmd", "/c", "cls").inheritIO().start().waitFor();
                return;
            }
        } catch (Exception ignored) {
        }
        System.out.print("\033[H\033[2J");
        System.out.flush();
    }
}