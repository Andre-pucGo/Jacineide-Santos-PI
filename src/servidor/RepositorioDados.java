package servidor;

import modelo.Procedimento;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class RepositorioDados {
    private final Path caminhoProcedimentos;
    private final Path caminhoInstituicao;
    private volatile List<Procedimento> procedimentos = List.of();
    private volatile Map<String, String> dadosInstituicao = Map.of();
    private final Map<Integer, AtomicInteger> consultasPorProcedimento = new ConcurrentHashMap<>();

    public RepositorioDados(String caminhoProcedimentos, String caminhoInstituicao) throws IOException {
        this.caminhoProcedimentos = Path.of(caminhoProcedimentos);
        this.caminhoInstituicao = Path.of(caminhoInstituicao);
        recarregar();
    }

    public synchronized void recarregar() throws IOException {
        this.procedimentos = carregarProcedimentos();
        this.dadosInstituicao = carregarInstituicao();
    }

    private List<Procedimento> carregarProcedimentos() throws IOException {
        List<String> linhas = Files.readAllLines(caminhoProcedimentos, StandardCharsets.UTF_8);
        List<Procedimento> lista = new ArrayList<>();

        for (int i = 1; i < linhas.size(); i++) {
            String linha = linhas.get(i).trim();
            if (linha.isEmpty()) {
                continue;
            }
            String[] partes = linha.split(";", -1);
            if (partes.length < 7) {
                continue;
            }
            boolean ativo = partes[6].trim().equalsIgnoreCase("SIM");
            if (!ativo) {
                continue;
            }
            lista.add(new Procedimento(
                    Integer.parseInt(partes[0].trim()),
                    partes[1].trim(),
                    partes[2].trim(),
                    Integer.parseInt(partes[3].trim()),
                    new BigDecimal(partes[4].trim().replace(",", ".")),
                    partes[5].trim(),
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
            String chave = linha.substring(0, separador).trim();
            String valor = linha.substring(separador + 1).trim();
            mapa.put(chave, valor);
        }
        return Map.copyOf(mapa);
    }

    public List<Procedimento> listarTodos() {
        return procedimentos;
    }

    public List<String> listarCategorias() {
        return procedimentos.stream()
                .map(Procedimento::categoria)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    public List<Procedimento> buscar(String termo) {
        String termoNormalizado = normalizar(termo);
        return procedimentos.stream()
                .filter(p -> normalizar(p.nome()).contains(termoNormalizado)
                        || normalizar(p.categoria()).contains(termoNormalizado)
                        || normalizar(p.cuidados()).contains(termoNormalizado))
                .toList();
    }

    public Optional<Procedimento> buscarPorId(int id) {
        Optional<Procedimento> encontrado = procedimentos.stream()
                .filter(p -> p.id() == id)
                .findFirst();
        encontrado.ifPresent(p -> consultasPorProcedimento
                .computeIfAbsent(p.id(), k -> new AtomicInteger(0))
                .incrementAndGet());
        return encontrado;
    }

    public String obterDadoInstituicao(String chave) {
        return dadosInstituicao.getOrDefault(chave, "Não informado");
    }

    public List<String> obterEstatisticas() {
        if (consultasPorProcedimento.isEmpty()) {
            return List.of("Nenhuma consulta detalhada registrada nesta sessão.");
        }
        Map<Integer, String> nomes = new HashMap<>();
        for (Procedimento p : procedimentos) {
            nomes.put(p.id(), p.nome());
        }
        return consultasPorProcedimento.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue().get(), a.getValue().get()))
                .map(e -> String.format("ID %d | %s | Consultas: %d",
                        e.getKey(),
                        nomes.getOrDefault(e.getKey(), "Procedimento removido"),
                        e.getValue().get()))
                .toList();
    }

    private static String normalizar(String texto) {
        String semAcento = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return semAcento.toLowerCase(Locale.ROOT);
    }
}