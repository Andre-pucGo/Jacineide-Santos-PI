package modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Procedimento(
        int id,
        String categoria,
        String nome,
        int duracaoMin,
        BigDecimal valor,
        String cuidados,
        boolean ativo
) {
    public BigDecimal calcularSinal() {
        return valor.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
    }
}