package io.github.betobelch.turno.painel.dominio;

import io.github.betobelch.turno.regras.dominio.Alocacao;
import io.github.betobelch.turno.regras.dominio.HorarioTurno;
import io.github.betobelch.turno.regras.dominio.Intervalo;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Quem está trabalhando em um instante e quem entra em seguida.
 *
 * @param proximos quem entra no próximo horário de início, dentro das próximas 24 horas
 */
public record Presenca(List<Item> trabalhando, List<Item> proximos) {

    public record Item(Alocacao alocacao, Intervalo intervalo) {}

    public static Presenca em(
            Instant agora, Collection<Alocacao> alocacoes, Map<String, HorarioTurno> turnos, ZoneId fuso) {
        long minuto = Math.floorDiv(agora.getEpochSecond(), 60L);
        List<Item> itens = alocacoes.stream()
                .map(a -> new Item(a, turnos.get(a.turnoId()).em(a.data(), fuso)))
                .toList();
        long ateAmanha = minuto + Duration.ofDays(1).toMinutes();
        List<Item> futuros = itens.stream()
                .filter(i -> i.intervalo().inicio() > minuto && i.intervalo().inicio() <= ateAmanha)
                .toList();
        long proximoInicio =
                futuros.stream().mapToLong(i -> i.intervalo().inicio()).min().orElse(0);
        return new Presenca(
                itens.stream()
                        .filter(i -> i.intervalo().inicio() <= minuto
                                && minuto < i.intervalo().fim())
                        .toList(),
                futuros.stream()
                        .filter(i -> i.intervalo().inicio() == proximoInicio)
                        .toList());
    }
}
