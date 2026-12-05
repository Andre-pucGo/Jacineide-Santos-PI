package servidor;

import modelo.Agendamento;
import modelo.Servico;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class RepositorioDados {
    private static final String CABECALHO_AGENDAMENTOS =
            "id;data;hora_inicio;hora_fim;servico_id;servico_nome;cliente_nome;cliente_telefone;status";
    private static final DateTimeFormatter FMT_DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final Path caminhoServicos;
    private final Path caminhoInstituicao;
    private final Path caminhoAgendamentos;

    private volatile List<Servico> servicos = List.of();
    private volatile Map<String, String> dadosInstituicao = Map.of();
    private final List<Agendamento> agendamentos = new ArrayList<>();

    public RepositorioDados(
            String caminhoServicos,
            String caminhoInstituicao,
            String caminhoAgendamentos
    ) throws IOException {
        this.caminhoServicos = Path.of(caminhoServicos);
        this.caminhoInstituicao = Path.of(caminhoInstituicao);
        this.caminhoAgendamentos = Path.of(caminhoAgendamentos);
        recarregar();
    }

    public synchronized void recarregar() throws IOException {
        this.servicos = carregarServicos();
        this.dadosInstituicao = carregarInstituicao();
        this.agendamentos.clear();
        this.agendamentos.addAll(carregarAgendamentos());
    }

    private List<Servico> carregarServicos() throws IOException {
        List<String> linhas = Files.readAllLines(caminhoServicos, StandardCharsets.UTF_8);
        List<Servico> lista = new ArrayList<>();

        for (int i = 1; i < linhas.size(); i++) {
            String linha = linhas.get(i).trim();
            if (linha.isEmpty()) {
                continue;
            }
            String[] partes = linha.split(";", -1);
            if (partes.length < 6) {
                continue;
            }
            if (!partes[5].trim().equalsIgnoreCase("SIM")) {
                continue;
            }
            lista.add(new Servico(
                    Integer.parseInt(partes[0].trim()),
                    partes[1].trim(),
                    partes[2].trim(),
                    Integer.parseInt(partes[3].trim()),
                    new BigDecimal(partes[4].trim().replace(",", ".")),
                    true
            ));
        }
        return List.copyOf(lista);
    }

    private Map<String, String> carregarInstituicao() throws IOException {
        List<String> linhas = Files.readAllLines(caminhoInstituicao, StandardCharsets.UTF_8);
        Map<String, String> mapa = new LinkedHashMap<>();

        for (int i = 1; i < linhas.size(); i++) {
            String linha = linhas.get(i).trim();
            if (linha.isEmpty()) {
                continue;
            }
            int separador = linha.indexOf(';');
            if (separador <= 0) {
                continue;
            }
            mapa.put(linha.substring(0, separador).trim(), linha.substring(separador + 1).trim());
        }
        return Map.copyOf(mapa);
    }

    private List<Agendamento> carregarAgendamentos() throws IOException {
        if (!Files.exists(caminhoAgendamentos)) {
            if (caminhoAgendamentos.getParent() != null) {
                Files.createDirectories(caminhoAgendamentos.getParent());
            }
            Files.writeString(caminhoAgendamentos, CABECALHO_AGENDAMENTOS + System.lineSeparator(), StandardCharsets.UTF_8);
            return List.of();
        }

        List<String> linhas = Files.readAllLines(caminhoAgendamentos, StandardCharsets.UTF_8);
        List<Agendamento> lista = new ArrayList<>();

        for (int i = 1; i < linhas.size(); i++) {
            String linha = linhas.get(i).trim();
            if (linha.isEmpty()) {
                continue;
            }
            String[] p = linha.split(";", -1);
            if (p.length < 9) {
                continue;
            }
            lista.add(new Agendamento(
                    Integer.parseInt(p[0].trim()),
                    LocalDate.parse(p[1].trim()),
                    LocalTime.parse(p[2].trim()),
                    LocalTime.parse(p[3].trim()),
                    Integer.parseInt(p[4].trim()),
                    p[5].trim(),
                    p[6].trim(),
                    p[7].trim(),
                    p[8].trim().toUpperCase(Locale.ROOT)
            ));
        }
        return lista;
    }

    private void salvarAgendamentos() throws IOException {
        List<String> linhas = new ArrayList<>();
        linhas.add(CABECALHO_AGENDAMENTOS);
        for (Agendamento a : agendamentos) {
            linhas.add(a.paraLinhaCsv());
        }
        Files.write(caminhoAgendamentos, linhas, StandardCharsets.UTF_8);
    }

    public List<Servico> listarServicos() {
        return servicos;
    }

    public Optional<Servico> buscarServicoPorId(int id) {
        return servicos.stream().filter(s -> s.id() == id).findFirst();
    }

    public String obterDadoInstituicao(String chave) {
        return dadosInstituicao.getOrDefault(chave, "Não informado");
    }

    public synchronized List<LocalTime> calcularHorariosLivres(LocalDate data, int servicoId) {
        Servico servico = buscarServicoPorId(servicoId)
                .orElseThrow(() -> new IllegalArgumentException("Serviço não encontrado para o ID " + servicoId));

        LocalTime abertura = LocalTime.parse(dadosInstituicao.getOrDefault("hora_abertura", "08:00"));
        LocalTime fechamento = LocalTime.parse(dadosInstituicao.getOrDefault("hora_fechamento", "18:00"));
        int intervaloMin = Integer.parseInt(dadosInstituicao.getOrDefault("intervalo_min", "30"));

        List<LocalTime> livres = new ArrayList<>();
        int inicioSeg = abertura.toSecondOfDay();
        int fimDiaSeg = fechamento.toSecondOfDay();
        int duracaoSeg = servico.duracaoMin() * 60;
        int passoSeg = intervaloMin * 60;

        for (int t = inicioSeg; t + duracaoSeg <= fimDiaSeg; t += passoSeg) {
            LocalTime inicio = LocalTime.ofSecondOfDay(t);
            LocalTime fim = LocalTime.ofSecondOfDay(t + duracaoSeg);
            if (!existeConflitoConfirmado(data, inicio, fim, -1)) {
                livres.add(inicio);
            }
        }
        return livres;
    }

    public synchronized Agendamento solicitarAgendamento(
            LocalDate data,
            LocalTime horaInicio,
            int servicoId,
            String clienteNome,
            String clienteTelefone
    ) throws IOException {
        Servico servico = buscarServicoPorId(servicoId)
                .orElseThrow(() -> new IllegalArgumentException("Serviço não encontrado para o ID " + servicoId));

        String nomeLimpo = limparCampoCsv(clienteNome);
        String telefoneLimpo = limparCampoCsv(clienteTelefone);

        if (nomeLimpo.isEmpty()) {
            throw new IllegalArgumentException("Informe o nome da cliente.");
        }
        if (telefoneLimpo.replaceAll("\\D", "").length() < 8) {
            throw new IllegalArgumentException("Informe um telefone/WhatsApp válido com DDD.");
        }

        LocalTime abertura = LocalTime.parse(dadosInstituicao.getOrDefault("hora_abertura", "08:00"));
        LocalTime fechamento = LocalTime.parse(dadosInstituicao.getOrDefault("hora_fechamento", "18:00"));
        int fimSeg = horaInicio.toSecondOfDay() + servico.duracaoMin() * 60;

        if (horaInicio.isBefore(abertura) || fimSeg > fechamento.toSecondOfDay()) {
            throw new IllegalArgumentException(
                    "Horário fora do expediente (" + abertura.format(FMT_HORA) + " às " + fechamento.format(FMT_HORA) + ").");
        }

        LocalTime horaFim = LocalTime.ofSecondOfDay(fimSeg);
        if (existeConflitoConfirmado(data, horaInicio, horaFim, -1)) {
            throw new IllegalArgumentException("Horário indisponível: já existe um atendimento confirmado nesse intervalo.");
        }

        int proximoId = agendamentos.stream().mapToInt(Agendamento::id).max().orElse(0) + 1;
        Agendamento novo = new Agendamento(
                proximoId,
                data,
                horaInicio,
                horaFim,
                servico.id(),
                servico.nome(),
                nomeLimpo,
                telefoneLimpo,
                "PENDENTE"
        );
        agendamentos.add(novo);
        salvarAgendamentos();
        return novo;
    }

    public synchronized List<Agendamento> listarPendentes() {
        return agendamentos.stream()
                .filter(a -> a.status().equals("PENDENTE"))
                .sorted(Comparator.comparing(Agendamento::data).thenComparing(Agendamento::horaInicio))
                .toList();
    }

    public synchronized List<Agendamento> listarAgendaDia(LocalDate data) {
        return agendamentos.stream()
                .filter(a -> a.data().equals(data))
                .sorted(Comparator.comparing(Agendamento::horaInicio))
                .toList();
    }

    public synchronized Agendamento confirmarAgendamento(int id) throws IOException {
        for (int i = 0; i < agendamentos.size(); i++) {
            Agendamento atual = agendamentos.get(i);
            if (atual.id() == id) {
                if (atual.status().equals("CONFIRMADO")) {
                    throw new IllegalArgumentException("O agendamento ID " + id + " já está confirmado.");
                }
                if (existeConflitoConfirmado(atual.data(), atual.horaInicio(), atual.horaFim(), atual.id())) {
                    throw new IllegalArgumentException(
                            "Não é possível confirmar: já existe outro atendimento confirmado nesse horário.");
                }
                Agendamento confirmado = atual.comStatus("CONFIRMADO");
                agendamentos.set(i, confirmado);
                salvarAgendamentos();
                return confirmado;
            }
        }
        throw new IllegalArgumentException("Agendamento não encontrado para o ID " + id);
    }

    public synchronized Agendamento recusarAgendamento(int id) throws IOException {
        for (int i = 0; i < agendamentos.size(); i++) {
            Agendamento atual = agendamentos.get(i);
            if (atual.id() == id) {
                if (atual.status().equals("RECUSADO")) {
                    throw new IllegalArgumentException("O agendamento ID " + id + " já está recusado.");
                }
                Agendamento recusado = atual.comStatus("RECUSADO");
                agendamentos.set(i, recusado);
                salvarAgendamentos();
                return recusado;
            }
        }
        throw new IllegalArgumentException("Agendamento não encontrado para o ID " + id);
    }

    public String gerarLinkWhatsAppConfirmacao(Agendamento a) {
        String digitos = a.clienteTelefone().replaceAll("\\D", "");
        if (digitos.length() == 10 || digitos.length() == 11) {
            digitos = "55" + digitos;
        }
        String mensagem = String.format(
                "Olá, %s! Seu agendamento no %s foi CONFIRMADO para o dia %s às %s (%s). Endereço: %s",
                a.clienteNome(),
                obterDadoInstituicao("nome"),
                a.data().format(FMT_DATA_BR),
                a.horaInicio().format(FMT_HORA),
                a.servicoNome(),
                obterDadoInstituicao("endereco"));

        String textoCodificado = URLEncoder.encode(mensagem, StandardCharsets.UTF_8).replace("+", "%20");
        return "https://wa.me/" + digitos + "?text=" + textoCodificado;
    }

    private boolean existeConflitoConfirmado(LocalDate data, LocalTime inicio, LocalTime fim, int ignorarId) {
        return agendamentos.stream()
                .filter(a -> a.id() != ignorarId)
                .filter(a -> a.status().equals("CONFIRMADO"))
                .filter(a -> a.data().equals(data))
                .anyMatch(a -> a.conflitaCom(inicio, fim));
    }

    private static String limparCampoCsv(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.replace(";", ",").replace("\r", " ").replace("\n", " ").trim();
    }
}