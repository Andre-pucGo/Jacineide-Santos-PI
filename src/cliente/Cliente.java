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
                    case "1" -> telaCatalogo(teclado, saida, entrada);
                    case "2" -> telaCategorias(teclado, saida, entrada);
                    case "3" -> telaPesquisar(teclado, saida, entrada);
                    case "4" -> telaDetalhar(teclado, saida, entrada);
                    case "5" -> telaSimples("HORÁRIOS DE ATENDIMENTO", "HORARIOS", teclado, saida, entrada);
                    case "6" -> telaSimples("REGRAS E CONTATOS", "POLITICAS", teclado, saida, entrada);
                    case "7" -> telaModoEstudio(teclado, saida, entrada);
                    case "0" -> {
                        limparTela();
                        executarComando("SAIR", saida, entrada);
                        executando = false;
                    }
                    default -> {
                        limparTela();
                        System.out.println("Opção inválida. Digite um número de 0 a 7.");
                        aguardarVoltar(teclado, "Voltar ao menu principal");
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Não foi possível conectar ao servidor seguro: " + e.getMessage());
        }
    }

    private static void telaCatalogo(Scanner teclado, BufferedWriter saida, BufferedReader entrada) throws IOException {
        while (true) {
            limparTela();
            System.out.println(">>> CATÁLOGO DE PROCEDIMENTOS <<<");
            executarComando("LISTAR", saida, entrada);
            System.out.println("1. Ver detalhes de um procedimento (por ID)");
            System.out.println("0. Voltar ao menu principal");
            System.out.print("Escolha uma opção: ");
            if (!teclado.hasNextLine()) {
                return;
            }
            String op = teclado.nextLine().trim();

            if (op.equals("0")) {
                return;
            } else if (op.equals("1")) {
                System.out.print("Digite o ID do procedimento: ");
                if (!teclado.hasNextLine()) {
                    return;
                }
                String id = teclado.nextLine().trim();
                limparTela();
                System.out.println(">>> DETALHES DO PROCEDIMENTO <<<");
                executarComando("DETALHAR " + id, saida, entrada);
                aguardarVoltar(teclado, "Voltar ao catálogo");
            }
        }
    }

    private static void telaCategorias(Scanner teclado, BufferedWriter saida, BufferedReader entrada) throws IOException {
        while (true) {
            limparTela();
            System.out.println(">>> CATEGORIAS <<<");
            executarComando("CATEGORIAS", saida, entrada);
            System.out.println("1. Filtrar procedimentos por categoria");
            System.out.println("0. Voltar ao menu principal");
            System.out.print("Escolha uma opção: ");
            if (!teclado.hasNextLine()) {
                return;
            }
            String op = teclado.nextLine().trim();

            if (op.equals("0")) {
                return;
            } else if (op.equals("1")) {
                System.out.print("Digite o nome da categoria: ");
                if (!teclado.hasNextLine()) {
                    return;
                }
                String categoria = teclado.nextLine().trim();
                limparTela();
                System.out.println(">>> PROCEDIMENTOS EM: " + categoria.toUpperCase() + " <<<");
                executarComando("BUSCAR " + categoria, saida, entrada);
                aguardarVoltar(teclado, "Voltar às categorias");
            }
        }
    }

    private static void telaPesquisar(Scanner teclado, BufferedWriter saida, BufferedReader entrada) throws IOException {
        while (true) {
            limparTela();
            System.out.println(">>> PESQUISAR PROCEDIMENTO <<<");
            System.out.print("Digite o termo de busca (ou 0 para voltar ao menu): ");
            if (!teclado.hasNextLine()) {
                return;
            }
            String termo = teclado.nextLine().trim();
            if (termo.equals("0")) {
                return;
            }

            limparTela();
            System.out.println(">>> RESULTADO DA PESQUISA: " + termo + " <<<");
            executarComando("BUSCAR " + termo, saida, entrada);

            while (true) {
                System.out.println("1. Nova pesquisa");
                System.out.println("2. Ver detalhes de um procedimento (por ID)");
                System.out.println("0. Voltar ao menu principal");
                System.out.print("Escolha uma opção: ");
                if (!teclado.hasNextLine()) {
                    return;
                }
                String op = teclado.nextLine().trim();

                if (op.equals("0")) {
                    return;
                } else if (op.equals("1")) {
                    break;
                } else if (op.equals("2")) {
                    System.out.print("Digite o ID do procedimento: ");
                    if (!teclado.hasNextLine()) {
                        return;
                    }
                    String id = teclado.nextLine().trim();
                    limparTela();
                    System.out.println(">>> DETALHES DO PROCEDIMENTO <<<");
                    executarComando("DETALHAR " + id, saida, entrada);
                    aguardarVoltar(teclado, "Voltar ao menu principal");
                    return;
                }
            }
        }
    }

    private static void telaDetalhar(Scanner teclado, BufferedWriter saida, BufferedReader entrada) throws IOException {
        while (true) {
            limparTela();
            System.out.println(">>> DETALHES DO PROCEDIMENTO <<<");
            System.out.print("Digite o ID do procedimento (ou 0 para voltar ao menu): ");
            if (!teclado.hasNextLine()) {
                return;
            }
            String id = teclado.nextLine().trim();
            if (id.equals("0")) {
                return;
            }

            limparTela();
            System.out.println(">>> DETALHES DO PROCEDIMENTO <<<");
            executarComando("DETALHAR " + id, saida, entrada);

            while (true) {
                System.out.println("1. Consultar outro procedimento");
                System.out.println("0. Voltar ao menu principal");
                System.out.print("Escolha uma opção: ");
                if (!teclado.hasNextLine()) {
                    return;
                }
                String op = teclado.nextLine().trim();

                if (op.equals("0")) {
                    return;
                } else if (op.equals("1")) {
                    break;
                }
            }
        }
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

    private static void telaModoEstudio(Scanner teclado, BufferedWriter saida, BufferedReader entrada) throws IOException {
        limparTela();
        System.out.println(">>> MODO ESTÚDIO (ACESSO RESTRITO) <<<");
        System.out.print("Informe a chave de acesso (ou 0 para voltar): ");
        if (!teclado.hasNextLine()) {
            return;
        }
        String chave = teclado.nextLine().trim();
        if (chave.equals("0")) {
            return;
        }

        limparTela();
        boolean autenticado = executarComando("AUTH " + chave, saida, entrada);
        if (!autenticado) {
            aguardarVoltar(teclado, "Voltar ao menu principal");
            return;
        }

        while (true) {
            limparTela();
            System.out.println("""
                    ---------------- MODO ESTÚDIO ----------------
                    1. Recarregar catálogo (CSV)
                    2. Ver estatísticas de consultas
                    0. Voltar ao menu principal
                    ----------------------------------------------""");
            System.out.print("Escolha uma opção: ");
            if (!teclado.hasNextLine()) {
                return;
            }
            String op = teclado.nextLine().trim();

            switch (op) {
                case "1" -> {
                    limparTela();
                    System.out.println(">>> ATUALIZAÇÃO DO CATÁLOGO <<<");
                    executarComando("RECARREGAR", saida, entrada);
                    aguardarVoltar(teclado, "Voltar ao Modo Estúdio");
                }
                case "2" -> {
                    limparTela();
                    System.out.println(">>> ESTATÍSTICAS DE CONSULTAS <<<");
                    executarComando("ESTATISTICAS", saida, entrada);
                    aguardarVoltar(teclado, "Voltar ao Modo Estúdio");
                }
                case "0" -> {
                    return;
                }
                default -> {
                    limparTela();
                    System.out.println("Opção inválida.");
                    aguardarVoltar(teclado, "Voltar ao Modo Estúdio");
                }
            }
        }
    }

    private static void exibirCabecalho(String protocolo) {
        System.out.println("====================================================");
        System.out.println("   Studio Adriana Butatá");
        System.out.println("   Conexão protegida via " + protocolo);
        System.out.println("====================================================");
    }

    private static void exibirMenuPrincipal() {
        System.out.println("""
                ---------------- MENU DE CONSULTA ----------------
                1. Catálogo de procedimentos
                2. Ver categorias
                3. Pesquisar procedimento
                4. Detalhes do procedimento, sinal (50%) e agendamento
                5. Horários de atendimento
                6. Regras de agendamento, desmarcação e contatos
                7. Modo Estúdio (equipe interna)
                0. Sair
                --------------------------------------------------""");
    }

    private static boolean executarComando(String comando, BufferedWriter saida, BufferedReader entrada) throws IOException {
        saida.write(comando + "\n");
        saida.flush();

        String status = entrada.readLine();
        if (status == null) {
            throw new IOException("Conexão encerrada pelo servidor.");
        }

        System.out.println("====================================================");
        boolean sucesso = status.startsWith("OK");
        if (!sucesso) {
            System.out.println("[AVISO] " + status.replaceFirst("^ERRO\\s*", ""));
        }

        String linha;
        while ((linha = entrada.readLine()) != null && !linha.equals("FIM")) {
            System.out.println(linha);
        }
        System.out.println("====================================================");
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