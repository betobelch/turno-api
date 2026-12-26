package io.github.betobelch.turno.escala.dominio;

import io.github.betobelch.turno.regras.dominio.Alocacao;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Escalados contra necessários. A sobra de um posto não esconde a falta de outro. */
public record Cobertura(String turnoId, int necessarios, int preenchidos, int faltam, int sobram, List<Item> itens) {

    /** @param habilidades só conta quem tem todas */
    public record Necessidade(
            String id, String postoId, String turnoId, Set<DayOfWeek> dias, int quantidade, Set<String> habilidades) {}

    public record Item(Necessidade necessidade, int escalados) {

        public int faltam() {
            return Math.max(0, necessidade.quantidade() - escalados);
        }
    }

    public static List<Cobertura> doDia(
            LocalDate data,
            Collection<Necessidade> necessidades,
            Collection<Alocacao> alocacoes,
            Map<String, Set<String>> habilidadesPorPessoa) {
        Map<String, List<Item>> porTurno = new LinkedHashMap<>();
        for (Necessidade necessidade : necessidades) {
            if (!necessidade.dias().contains(data.getDayOfWeek())) {
                continue;
            }
            int escalados = (int) alocacoes.stream()
                    .filter(a -> a.data().equals(data)
                            && a.turnoId().equals(necessidade.turnoId())
                            && a.postoId().equals(necessidade.postoId())
                            && habilidadesPorPessoa
                                    .getOrDefault(a.funcionarioId(), Set.of())
                                    .containsAll(necessidade.habilidades()))
                    .count();
            porTurno.computeIfAbsent(necessidade.turnoId(), t -> new ArrayList<>())
                    .add(new Item(necessidade, escalados));
        }
        return porTurno.entrySet().stream()
                .map(e -> somar(e.getKey(), e.getValue()))
                .toList();
    }

    private static Cobertura somar(String turnoId, List<Item> itens) {
        int necessarios =
                itens.stream().mapToInt(i -> i.necessidade().quantidade()).sum();
        int faltam = itens.stream().mapToInt(Item::faltam).sum();
        int escalados = itens.stream().mapToInt(Item::escalados).sum();
        int preenchidos = necessarios - faltam;
        return new Cobertura(turnoId, necessarios, preenchidos, faltam, escalados - preenchidos, itens);
    }
}
