package io.github.betobelch.turno.regras.dominio;

import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Os cadastros que o motor consulta, já indexados. */
public final class ContextoRegras {

    private final ZoneId fuso;
    private final Map<String, Pessoa> pessoas;
    private final Map<String, HorarioTurno> turnos;
    private final Map<String, Set<String>> habilidadesPorPosto;
    private final Map<String, String> nomesDeHabilidades;
    private final Map<String, List<ConfiguracaoRegra>> regrasPorSetor;

    /**
     * @param habilidadesPorPosto habilidades exigidas, por posto
     * @param regrasPorSetor regras da unidade a que cada setor pertence
     */
    public ContextoRegras(
            ZoneId fuso,
            Collection<Pessoa> pessoas,
            Collection<HorarioTurno> turnos,
            Map<String, Set<String>> habilidadesPorPosto,
            Map<String, String> nomesDeHabilidades,
            Map<String, List<ConfiguracaoRegra>> regrasPorSetor) {
        this.fuso = fuso;
        this.pessoas = pessoas.stream().collect(Collectors.toUnmodifiableMap(Pessoa::id, Function.identity()));
        this.turnos = turnos.stream().collect(Collectors.toUnmodifiableMap(HorarioTurno::id, Function.identity()));
        this.habilidadesPorPosto = Map.copyOf(habilidadesPorPosto);
        this.nomesDeHabilidades = Map.copyOf(nomesDeHabilidades);
        this.regrasPorSetor = Map.copyOf(regrasPorSetor);
    }

    public ZoneId fuso() {
        return fuso;
    }

    Pessoa pessoa(String id) {
        return pessoas.get(id);
    }

    HorarioTurno turno(String id) {
        return turnos.get(id);
    }

    Set<String> habilidadesDoPosto(String postoId) {
        return habilidadesPorPosto.getOrDefault(postoId, Set.of());
    }

    String nomeDaHabilidade(String id) {
        return nomesDeHabilidades.getOrDefault(id, id);
    }

    List<ConfiguracaoRegra> regrasDe(Pessoa pessoa) {
        return regrasPorSetor.getOrDefault(pessoa.setorId(), List.of()).stream()
                .filter(ConfiguracaoRegra::ativa)
                .toList();
    }
}
