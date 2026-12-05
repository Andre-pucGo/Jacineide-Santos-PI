package servidor;

import seguranca.Autenticador;
import seguranca.ConfiguracaoTLS;

import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import java.io.*;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Servidor {
    private static final int PORTA_PADRAO = 5000;
    private static final int MAX_CONEXOES = 10;
    private static final int TIMEOUT_MS = 300_000;
    private static final int LIMITE_LINHA = 256;

    private static final String CAMINHO_KEYSTORE = "certs/servidor.p12";
    private static final String SENHA_KEYSTORE = System.getenv().getOrDefault("STUDIO_KEYSTORE_PASS", "studio123");
    private static final String CHAVE_ADMIN = System.getenv("SALAO_ADMIN_KEY") != null
            ? System.getenv("SALAO_ADMIN_KEY")
            : System.getenv().getOrDefault("STUDIO_ADMIN_KEY", "jacineide2026");

    public static void main(String[] args) {
        int porta = args.length > 0 ? Integer.parseInt(args[0]) : PORTA_PADRAO;

        try {
            RepositorioDados repositorio = new RepositorioDados(
                    "dados/servicos.csv",
                    "dados/instituicao.csv",
                    "dados/agendamentos.csv"
            );
            Autenticador autenticador = new Autenticador(CHAVE_ADMIN);
            AuditoriaLog auditoria = new AuditoriaLog("logs/servidor.log");

            ExecutorService pool = Executors.newFixedThreadPool(MAX_CONEXOES);

            try (SSLServerSocket servidor = ConfiguracaoTLS.criarServidorTLS(
                    porta, CAMINHO_KEYSTORE, SENHA_KEYSTORE.toCharArray())) {

                System.out.println("============================================================");
                System.out.println(" Servidor Seguro (TLS) - Jacineide Santos Aconchego & Beleza");
                System.out.println(" Porta: " + porta + " | Pool máximo: " + MAX_CONEXOES + " conexões");
                System.out.println("============================================================");

                while (true) {
                    SSLSocket cliente = (SSLSocket) servidor.accept();
                    pool.submit(() -> atenderCliente(cliente, repositorio, autenticador, auditoria));
                }
            } finally {
                pool.shutdown();
            }
        } catch (Exception e) {
            System.err.println("Erro ao iniciar servidor: " + e.getMessage());
        }
    }

    private static void atenderCliente(
            SSLSocket socket,
            RepositorioDados repositorio,
            Autenticador autenticador,
            AuditoriaLog auditoria
    ) {
        String origem = socket.getRemoteSocketAddress().toString();
        ProcessadorComandos processador = new ProcessadorComandos(repositorio, autenticador);

        try (socket;
             BufferedReader entrada = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter saida = new BufferedWriter(
                     new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {

            socket.setSoTimeout(TIMEOUT_MS);
            socket.startHandshake();
            auditoria.registrar(origem, "CONEXAO_TLS_" + socket.getSession().getProtocol(), "OK");

            while (true) {
                String linha;
                try {
                    linha = lerLinhaLimitada(entrada, LIMITE_LINHA);
                } catch (IllegalArgumentException e) {
                    auditoria.registrar(origem, "LINHA_EXCEDIDA", "ERRO");
                    saida.write("ERRO Mensagem excede o limite de " + LIMITE_LINHA + " caracteres.\nFIM\n");
                    saida.flush();
                    continue;
                }

                if (linha == null) {
                    break;
                }

                String resposta = processador.processar(linha);
                String status = resposta.startsWith("OK") ? "OK" : "ERRO";
                auditoria.registrar(origem, linha, status);

                saida.write(resposta);
                saida.flush();

                if (linha.trim().equalsIgnoreCase("SAIR")) {
                    break;
                }
            }
        } catch (SocketTimeoutException e) {
            auditoria.registrar(origem, "TIMEOUT_INATIVIDADE", "ENCERRADO");
        } catch (IOException e) {
            auditoria.registrarErro(origem, e.getMessage());
        }
    }

    private static String lerLinhaLimitada(BufferedReader reader, int limite) throws IOException {
        StringBuilder sb = new StringBuilder();
        int ch;
        while ((ch = reader.read()) != -1) {
            if (ch == '\n') {
                return sb.toString();
            }
            if (ch == '\r') {
                continue;
            }
            if (sb.length() >= limite) {
                while ((ch = reader.read()) != -1 && ch != '\n') {
                }
                throw new IllegalArgumentException("Limite de linha excedido");
            }
            sb.append((char) ch);
        }
        return sb.isEmpty() ? null : sb.toString();
    }
}