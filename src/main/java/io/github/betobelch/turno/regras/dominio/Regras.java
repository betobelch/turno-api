package io.github.betobelch.turno.regras.dominio;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** As seis regras configuráveis. Uma regra nova entra aqui e em {@link RegraId}; o motor não muda. */
final class Regras {

    static final Map<RegraId, Regra> TODAS = new EnumMap<>(Map.of(
            RegraId.DESCANSO_MINIMO, Regras::descansoMinimo,
            RegraId.FOLGA_SEMANAL, Regras::folgaSemanal,
            RegraId.HORAS_POR_SEMANA, Regras::horasPorSemana,
            RegraId.DIAS_SEGUIDOS, Regras::diasSeguidos,
            RegraId.HABILIDADE_OBRIGATORIA, Regras::habilidadeObrigatoria,
            RegraId.INDISPONIBILIDADE, Regras::indisponibilidade));

    /** Longe o bastante de qualquer data, sem estourar nas subtrações. */
    private static final long INFINITO = Long.MAX_VALUE / 4;

    private Regras() {}

    /** Tempo entre o fim de uma jornada e o início da seguinte. */
    private static List<Violacao> descansoMinimo(Regra.Entrada entrada) {
        long limite = entrada.configuracao().limiteEmMinutos();
        List<Violacao> achadas = new ArrayList<>();
        for (int i = 1; i < entrada.linha().size(); i++) {
            ItemDaLinha anterior = entrada.linha().get(i - 1);
            ItemDaLinha atual = entrada.linha().get(i);
            long descanso = atual.inicio() - anterior.fim();
            // Sobreposição é outro problema, tratado à parte.
            if (descanso < 0 || descanso >= limite) {
                continue;
            }
            achadas.add(entrada.violacao(atual, anterior.data() + "|" + atual.data())
                    .outraData(anterior.data())
                    .alocacoes(List.of(anterior, atual))
                    .medida(descanso, limite)
                    .criar(
                            limite - descanso,
                            "Descanso de %s entre o turno de %s e o de %s. O mínimo é %s."
                                    .formatted(
                                            Texto.horas(descanso),
                                            Texto.dia(anterior.data()),
                                            Texto.dia(atual.data()),
                                            Texto.horas(limite))));
        }
        return achadas;
    }

    /**
     * A maior pausa contínua da semana precisa chegar ao mínimo. Uma pausa conta inteira na semana em que começa,
     * mesmo que termine na segunda seguinte (é o caso de quem sai do turno da noite no domingo de manhã). Se começou
     * antes, conta só a parte desta semana.
     */
    private static List<Violacao> folgaSemanal(Regra.Entrada entrada) {
        long limite = entrada.configuracao().limiteEmMinutos();
        List<Violacao> achadas = new ArrayList<>();
        porSemana(entrada.linha()).forEach((segunda, itens) -> {
            Intervalo semana = Intervalo.dias(
                    segunda, segunda.plusDays(6), entrada.contexto().fuso());
            long maior = maiorPausa(entrada.linha(), semana);
            if (maior >= limite) {
                return;
            }
            achadas.add(entrada.violacao(itens.getLast(), segunda.toString())
                    .alocacoes(itens)
                    .medida(maior, limite)
                    .criar(
                            limite - maior,
                            "A maior folga da semana de %s é de %s. O mínimo é %s seguidas."
                                    .formatted(Texto.dia(segunda), Texto.horas(maior), Texto.horas(limite))));
        });
        return achadas;
    }

    private static long maiorPausa(List<ItemDaLinha> linha, Intervalo semana) {
        long maior = 0;
        long fimAnterior = -INFINITO;
        for (int i = 0; i <= linha.size(); i++) {
            boolean acabou = i == linha.size();
            long proximoInicio = acabou ? INFINITO : linha.get(i).inicio();
            boolean comecaNaSemana = fimAnterior >= semana.inicio() && fimAnterior < semana.fim();
            long pausa = comecaNaSemana
                    ? proximoInicio - fimAnterior
                    : Math.min(proximoInicio, semana.fim()) - Math.max(fimAnterior, semana.inicio());
            maior = Math.max(maior, pausa);
            fimAnterior = Math.max(fimAnterior, acabou ? INFINITO : linha.get(i).fim());
        }
        return maior;
    }

    /** Horas da semana, sem os intervalos, contadas no dia em que o turno começa. */
    private static List<Violacao> horasPorSemana(Regra.Entrada entrada) {
        long limite = entrada.configuracao().limiteEmMinutos();
        List<Violacao> achadas = new ArrayList<>();
        porSemana(entrada.linha()).forEach((segunda, itens) -> {
            long total = 0;
            ItemDaLinha estouro = null;
            for (ItemDaLinha item : itens) {
                total += item.turno()
                        .minutosTrabalhados(item.data(), entrada.contexto().fuso());
                if (total > limite && estouro == null) {
                    estouro = item;
                }
            }
            if (estouro != null) {
                achadas.add(entrada.violacao(estouro, segunda.toString())
                        .alocacoes(itens)
                        .medida(total, limite)
                        .criar(
                                total - limite,
                                "%s na semana de %s. O limite é %s."
                                        .formatted(Texto.horas(total), Texto.dia(segunda), Texto.horas(limite))));
            }
        });
        return achadas;
    }

    /** Dias seguidos com turno, sem parar na virada da semana ou do mês. */
    private static List<Violacao> diasSeguidos(Regra.Entrada entrada) {
        int limite = entrada.configuracao().limiteEmDias();
        List<Violacao> achadas = new ArrayList<>();
        for (List<ItemDaLinha> sequencia : sequencias(entrada.linha())) {
            if (sequencia.size() <= limite) {
                continue;
            }
            LocalDate primeiro = sequencia.getFirst().data();
            achadas.add(entrada.violacao(sequencia.get(limite), primeiro.toString())
                    .alocacoes(sequencia)
                    .medida(sequencia.size(), limite)
                    .criar(
                            sequencia.size() - limite,
                            "%d dias seguidos de trabalho a partir de %s. O limite é %d."
                                    .formatted(sequencia.size(), Texto.dia(primeiro), limite)));
        }
        return achadas;
    }

    private static List<List<ItemDaLinha>> sequencias(List<ItemDaLinha> linha) {
        List<List<ItemDaLinha>> todas = new ArrayList<>();
        LocalDate ultimo = null;
        for (ItemDaLinha item : linha) {
            if (item.data().equals(ultimo)) {
                continue;
            }
            if (ultimo == null || !ultimo.plusDays(1).equals(item.data())) {
                todas.add(new ArrayList<>());
            }
            todas.getLast().add(item);
            ultimo = item.data();
        }
        return todas;
    }

    private static List<Violacao> habilidadeObrigatoria(Regra.Entrada entrada) {
        List<Violacao> achadas = new ArrayList<>();
        for (ItemDaLinha item : entrada.linha()) {
            String posto = item.alocacao().postoId();
            List<String> faltantes = entrada.contexto().habilidadesDoPosto(posto).stream()
                    .filter(h -> !entrada.pessoa().habilidades().contains(h))
                    .sorted()
                    .toList();
            if (faltantes.isEmpty()) {
                continue;
            }
            List<String> nomes =
                    faltantes.stream().map(entrada.contexto()::nomeDaHabilidade).toList();
            achadas.add(entrada.violacao(item, item.data() + "|" + posto)
                    .habilidades(faltantes)
                    .criar(
                            faltantes.size(),
                            "O posto de %s exige: %s.".formatted(Texto.dia(item.data()), String.join(", ", nomes))));
        }
        return achadas;
    }

    /**
     * Folga fixa vale para o dia em que o turno começa. Período bloqueado vale para qualquer dia que o turno toque: o
     * turno da noite da véspera invade a manhã do primeiro dia.
     */
    private static List<Violacao> indisponibilidade(Regra.Entrada entrada) {
        List<Violacao> achadas = new ArrayList<>();
        for (ItemDaLinha item : entrada.linha()) {
            boolean folga = entrada.pessoa().folgasFixas().contains(item.data().getDayOfWeek());
            Optional<Pessoa.PeriodoBloqueado> bloqueio = entrada.pessoa().indisponibilidades().stream()
                    .filter(p ->
                            Intervalo.dias(p.de(), p.ate(), entrada.contexto().fuso())
                                            .minutosEmComum(item.intervalo())
                                    > 0)
                    .findFirst();
            if (!folga && bloqueio.isEmpty()) {
                continue;
            }
            boolean invade = bloqueio.isPresent() && bloqueio.get().de().isAfter(item.data());
            LocalDate dia = invade ? item.data().plusDays(1) : item.data();
            achadas.add(entrada.violacao(item, item.data().toString())
                    .outraData(dia)
                    .criar(1, "Funcionário indisponível em %s.".formatted(Texto.dia(dia))));
        }
        return achadas;
    }

    private static Map<LocalDate, List<ItemDaLinha>> porSemana(Collection<ItemDaLinha> linha) {
        Map<LocalDate, List<ItemDaLinha>> semanas = new LinkedHashMap<>();
        for (ItemDaLinha item : linha) {
            LocalDate segunda = item.data().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            semanas.computeIfAbsent(segunda, s -> new ArrayList<>()).add(item);
        }
        return semanas;
    }
}
