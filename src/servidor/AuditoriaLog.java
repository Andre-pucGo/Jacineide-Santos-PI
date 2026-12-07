package servidor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.*;

public final class AuditoriaLog {
    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final Logger logger;

    public AuditoriaLog(String caminhoArquivo) throws IOException {
        Path caminho = Path.of(caminhoArquivo);
        if (caminho.getParent() != null) {
            Files.createDirectories(caminho.getParent());
        }

        this.logger = Logger.getLogger("AuditoriaJacineide");
        this.logger.setUseParentHandlers(false);

        FileHandler handler = new FileHandler(caminhoArquivo, true);
        handler.setEncoding("UTF-8");
        handler.setFormatter(new Formatter() {
            @Override
            public String format(LogRecord record) {
                return String.format("[%s] [%s] %s%n",
                        LocalDateTime.now().format(FORMATO_DATA),
                        record.getLevel().getName(),
                        record.getMessage());
            }
        });
        this.logger.addHandler(handler);
    }

    public void registrar(String origem, String acao, String status) {
        String mensagem = String.format("cliente=%s | acao=%s | status=%s", origem, sanitizar(acao), status);
        logger.info(mensagem);
        System.out.println("[LOG] " + mensagem);
    }

    public void registrarErro(String origem, String detalhe) {
        String mensagem = String.format("cliente=%s | erro=%s", origem, detalhe);
        logger.warning(mensagem);
        System.err.println("[LOG] " + mensagem);
    }

    private String sanitizar(String acao) {
        if (acao == null) {
            return "";
        }
        String limpa = acao.trim();
        if (limpa.toUpperCase().startsWith("AUTH ")) {
            return "AUTH [CREDENCIAIS_OCULTADAS]";
        }
        return limpa;
    }
}
