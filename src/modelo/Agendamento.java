package modelo;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public record Agendamento(
        int id,
        LocalDate data,
        LocalTime horaInicio,
        LocalTime horaFim,
        int servicoId,
        String servicoNome,
        String clienteNome,
        String clienteTelefone,
        String status
) {
    private static final DateTimeFormatter FMT_HORA = DateTimeFormatter.ofPattern("HH:mm");

    public boolean conflitaCom(LocalTime outroInicio, LocalTime outroFim) {
        return horaInicio.isBefore(outroFim) && outroInicio.isBefore(horaFim);
    }

    public Agendamento comStatus(String novoStatus) {
        return new Agendamento(
                id, data, horaInicio, horaFim,
                servicoId, servicoNome, clienteNome, clienteTelefone, novoStatus
        );
    }

    public String paraLinhaCsv() {
        return String.join(";",
                String.valueOf(id),
                data.toString(),
                horaInicio.format(FMT_HORA),
                horaFim.format(FMT_HORA),
                String.valueOf(servicoId),
                servicoNome,
                clienteNome,
                clienteTelefone,
                status);
    }
}