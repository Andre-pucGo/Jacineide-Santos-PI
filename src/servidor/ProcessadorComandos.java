package servidor;

import modelo.Procedimento;
import seguranca.Autenticador;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class ProcessadorComandos {
    private static final Locale LOCALE_BR = Locale.of("pt", "BR");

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
            case "LISTAR" -> listar();
            case "CATEGORIAS" -> categorias();
            case "BUSCAR" -> buscar(argumento);
            case "DETALHAR" -> detalhar(argumento);
            case "HORARIOS" -> horarios();
            case "POLITICAS" -> politicas();
            case "AUTH" -> autenticar(argumento);
            case "RECARREGAR" -> recarregar();
            case "ESTATISTICAS" -> estatisticas();
            case "AJUDA" -> ajuda();
            case "SAIR" -> ok("Conexão encerrada. Obrigado por consultar o "
                    + repositorio.obterDadoInstituicao("nome") + "!");
            default -> erro("Comando desconhecido. Use AJUDA para consultar os comandos disponíveis.");
        };
    }

    private String listar() {
        List<Procedimento> lista = repositorio.listarTodos();
        if (lista.isEmpty()) {
            return ok("Nenhum procedimento cadastrado no momento.");
        }
        StringBuilder sb = new StringBuilder();
        sb.append("ID | Categoria | Procedimento | Valor\n");
        sb.append("-------------------------------------------------------------\n");
        for (Procedimento p : lista) {
            sb.append(String.format("%d | %s | %s | %s%n",
                    p.id(), p.categoria(), p.nome(), formatarMoeda(p.valor())));
        }
        return ok(sb.toString().trim());
    }

    private String categorias() {
        List<String> cats = repositorio.listarCategorias();
        if (cats.isEmpty()) {
            return ok("Nenhuma categoria disponível.");
        }
        StringBuilder sb = new StringBuilder("Categorias disponíveis:\n");
        for (String c : cats) {
            sb.append("- ").append(c).append("\n");
        }
        return ok(sb.toString().trim());
    }

    private String buscar(String termo) {
        if (termo.isEmpty()) {
            return erro("Informe um termo para busca. Exemplo: BUSCAR cilios");
        }
        List<Procedimento> encontrados = repositorio.buscar(termo);
        if (encontrados.isEmpty()) {
            return ok("Nenhum procedimento encontrado para: " + termo);
        }
        StringBuilder sb = new StringBuilder();
        sb.append("ID | Categoria | Procedimento | Valor\n");
        sb.append("-------------------------------------------------------------\n");
        for (Procedimento p : encontrados) {
            sb.append(String.format("%d | %s | %s | %s%n",
                    p.id(), p.categoria(), p.nome(), formatarMoeda(p.valor())));
        }
        return ok(sb.toString().trim());
    }

    private String detalhar(String argumento) {
        int id;
        try {
            id = Integer.parseInt(argumento);
        } catch (NumberFormatException e) {
            return erro("Informe um ID numérico válido. Exemplo: DETALHAR 1");
        }

        Optional<Procedimento> opt = repositorio.buscarPorId(id);
        if (opt.isEmpty()) {
            return erro("Procedimento não encontrado para o ID " + id);
        }

        Procedimento p = opt.get();
        String texto = String.format("""
                Procedimento : %s (ID %d)
                Categoria    : %s
                Duração      : %d minutos
                Valor total  : %s
                Sinal (50%%)  : %s (exigido para confirmação do agendamento)
                Cuidados     : %s
                Agendamento  : %s""",
                p.nome(),
                p.id(),
                p.categoria(),
                p.duracaoMin(),
                formatarMoeda(p.valor()),
                formatarMoeda(p.calcularSinal()),
                p.cuidados(),
                repositorio.obterDadoInstituicao("link_fresha"));

        return ok(texto);
    }

    private String horarios() {
        String texto = String.format("""
                Horários de Atendimento - %s
                - %s
                - %s""",
                repositorio.obterDadoInstituicao("nome"),
                repositorio.obterDadoInstituicao("horario_semana"),
                repositorio.obterDadoInstituicao("horario_sabado"));
        return ok(texto);
    }

    private String politicas() {
        String texto = String.format("""
                Regras e Contatos - %s
                - Sinal      : %s
                - Urgências  : %s
                - Telefone   : %s
                - WhatsApp   : %s
                - Agendar    : %s""",
                repositorio.obterDadoInstituicao("nome"),
                repositorio.obterDadoInstituicao("regra_sinal"),
                repositorio.obterDadoInstituicao("regra_urgencia"),
                repositorio.obterDadoInstituicao("telefone_whatsapp"),
                repositorio.obterDadoInstituicao("link_whatsapp"),
                repositorio.obterDadoInstituicao("link_fresha"));
        return ok(texto);
    }

    private String autenticar(String chave) {
        if (autenticador.validar(chave)) {
            this.autenticado = true;
            return ok("Modo Estúdio autenticado. Comandos liberados: RECARREGAR e ESTATISTICAS.");
        }
        return erro("Chave de acesso inválida.");
    }

    private String recarregar() {
        if (!autenticado) {
            return erro("Acesso negado. Autentique-se com AUTH <chave> primeiro.");
        }
        try {
            repositorio.recarregar();
            return ok("Catálogo e informações recarregados com sucesso ("
                    + repositorio.listarTodos().size() + " procedimentos ativos).");
        } catch (IOException e) {
            return erro("Falha ao ler arquivos CSV.");
        }
    }

    private String estatisticas() {
        if (!autenticado) {
            return erro("Acesso negado. Autentique-se com AUTH <chave> primeiro.");
        }
        StringBuilder sb = new StringBuilder("Procedimentos mais consultados:\n");
        for (String linha : repositorio.obterEstatisticas()) {
            sb.append("- ").append(linha).append("\n");
        }
        return ok(sb.toString().trim());
    }

    private String ajuda() {
        String texto = """
                Comandos disponíveis:
                LISTAR          - Lista todos os procedimentos ativos
                CATEGORIAS      - Lista as categorias disponíveis
                BUSCAR <termo>  - Pesquisa por nome, categoria ou cuidados
                DETALHAR <id>   - Exibe detalhes, sinal de 50% e link de agendamento
                HORARIOS        - Exibe horários de funcionamento
                POLITICAS       - Exibe regras de sinal, desmarcação e contatos
                AUTH <chave>    - Autentica o perfil da equipe do estúdio
                RECARREGAR      - Atualiza os dados dos CSVs (requer AUTH)
                ESTATISTICAS    - Mostra procedimentos mais consultados (requer AUTH)
                SAIR            - Encerra a conexão""";
        return ok(texto);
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