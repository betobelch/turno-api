package io.github.betobelch.turno.regras.dominio;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Confere os turnos com as regras de cada unidade. Não conhece Spring, banco nem HTTP: recebe os dados e devolve os
 * problemas. Segue o motor em TypeScript do front-end e passa pelos mesmos casos de teste.
 */
public final class MotorDeRegras {

    private static final Comparator<Violacao> POR_DATA =
            Comparator.comparing(Violacao::data).thenComparing(Violacao::gravidade);

    private final ContextoRegras contexto;

    public MotorDeRegras(ContextoRegras contexto) {
        this.contexto = contexto;
    }

    /** @param violacoes só o que a mudança causou ou piorou */
    public record Resultado(List<Violacao> violacoes) {

        public boolean permitido() {
            return violacoes.stream().noneMatch(Violacao::bloqueia);
        }
    }

    /** Todos os problemas de uma pessoa, dados os turnos dela. */
    public List<Violacao> avaliarPessoa(String funcionarioId, Collection<Alocacao> alocacoes) {
        Pessoa pessoa = contexto.pessoa(funcionarioId);
        if (pessoa == null) {
            return List.of();
        }
        List<ItemDaLinha> linha = linhaDoTempo(alocacoes);
        List<Violacao> achadas = new ArrayList<>(sobreposicoes(funcionarioId, linha));
        for (ConfiguracaoRegra configuracao : contexto.regrasDe(pessoa)) {
            Regra regra = Regras.TODAS.get(configuracao.regra());
            achadas.addAll(regra.avaliar(new Regra.Entrada(contexto, pessoa, linha, configuracao)));
        }
        return achadas;
    }

    /** Todos os problemas da escala, na ordem em que aparecem nos dias. */
    public List<Violacao> avaliarEscala(Collection<Alocacao> alocacoes) {
        return porPessoa(alocacoes).entrySet().stream()
                .flatMap(e -> avaliarPessoa(e.getKey(), e.getValue()).stream())
                .sorted(POR_DATA)
                .toList();
    }

    /**
     * Compara a escala antes e depois e aponta só o que a mudança causou. Assim, quem encontra uma escala com
     * problemas consegue consertá-la aos poucos.
     */
    public Resultado conferirMudanca(
            Collection<Alocacao> antes, Collection<Alocacao> depois, Collection<String> pessoas) {
        Map<String, List<Alocacao>> antigas = porPessoa(antes);
        Map<String, List<Alocacao>> novas = porPessoa(depois);
        return new Resultado(new LinkedHashSet<>(pessoas)
                .stream()
                        .flatMap(id -> causadas(
                                avaliarPessoa(id, antigas.getOrDefault(id, List.of())),
                                avaliarPessoa(id, novas.getOrDefault(id, List.of())))
                                .stream())
                        .sorted(POR_DATA)
                        .toList());
    }

    /** Confere a troca para as duas pessoas ao mesmo tempo. */
    public Resultado conferirTroca(Collection<Alocacao> alocacoes, Troca troca) {
        return conferirMudanca(alocacoes, troca.aplicar(alocacoes), List.of(troca.solicitanteId(), troca.colegaId()));
    }

    /**
     * O que existe depois e não existia antes, ou ficou pior. Uma sequência de dias que só encolheu muda de começo ou
     * de fim, mas continua sendo o mesmo problema antigo.
     */
    private static List<Violacao> causadas(List<Violacao> antes, List<Violacao> depois) {
        Map<String, Long> excessoAnterior = new HashMap<>();
        antes.forEach(v -> excessoAnterior.put(v.chave(), v.excesso()));
        return depois.stream()
                .filter(v -> v.excesso() > excessoAnterior.getOrDefault(v.chave(), 0L))
                .filter(v -> !encolheu(v, antes))
                .toList();
    }

    private static boolean encolheu(Violacao atual, List<Violacao> antes) {
        return atual.regra() == RegraId.DIAS_SEGUIDOS
                && antes.stream()
                        .filter(v -> v.regra() == RegraId.DIAS_SEGUIDOS)
                        .anyMatch(v -> Set.copyOf(v.alocacoes()).containsAll(atual.alocacoes()));
    }

    private List<ItemDaLinha> linhaDoTempo(Collection<Alocacao> alocacoes) {
        return alocacoes.stream()
                .filter(a -> contexto.turno(a.turnoId()) != null)
                .map(a -> {
                    HorarioTurno turno = contexto.turno(a.turnoId());
                    return new ItemDaLinha(a, turno, turno.em(a.data(), contexto.fuso()));
                })
                .sorted(Comparator.comparingLong(ItemDaLinha::inicio).thenComparingLong(ItemDaLinha::fim))
                .toList();
    }

    private static List<Violacao> sobreposicoes(String pessoaId, List<ItemDaLinha> linha) {
        List<Violacao> achadas = new ArrayList<>();
        ItemDaLinha ultimo = null;
        for (ItemDaLinha item : linha) {
            if (ultimo != null && item.inicio() < ultimo.fim()) {
                String chave = "%s|%s|%d|%d".formatted(ultimo.data(), item.data(), ultimo.inicio(), item.inicio());
                achadas.add(new ConstrutorDeViolacao(RegraId.SOBREPOSICAO, Gravidade.BLOQUEIA, pessoaId, item, chave)
                        .outraData(ultimo.data())
                        .alocacoes(List.of(ultimo, item))
                        .criar(
                                ultimo.fim() - item.inicio(),
                                "O turno de %s começa antes de terminar o de %s."
                                        .formatted(Texto.dia(item.data()), Texto.dia(ultimo.data()))));
            }
            if (ultimo == null || item.fim() > ultimo.fim()) {
                ultimo = item;
            }
        }
        return achadas;
    }

    private static Map<String, List<Alocacao>> porPessoa(Collection<Alocacao> alocacoes) {
        Map<String, List<Alocacao>> grupos = new LinkedHashMap<>();
        alocacoes.forEach(a -> grupos.computeIfAbsent(a.funcionarioId(), id -> new ArrayList<>())
                .add(a));
        return grupos;
    }
}
