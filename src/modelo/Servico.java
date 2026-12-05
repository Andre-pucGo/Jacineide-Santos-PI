package modelo;

import java.math.BigDecimal;

public record Servico(
        int id,
        String categoria,
        String nome,
        int duracaoMin,
        BigDecimal valor,
        boolean ativo
) {
}