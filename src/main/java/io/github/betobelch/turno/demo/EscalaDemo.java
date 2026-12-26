package io.github.betobelch.turno.demo;

import io.github.betobelch.turno.demo.EquipeDemo.Vaga;
import io.github.betobelch.turno.escala.Atribuicao;
import io.github.betobelch.turno.escala.Escala;
import io.github.betobelch.turno.regras.dominio.Alocacao;
import io.github.betobelch.turno.trocas.PedidoTroca;
import io.github.betobelch.turno.trocas.TurnoGuardado;
import io.github.betobelch.turno.trocas.dominio.AcaoTroca;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Quatro semanas de turnos em torno de hoje, com conflitos de propósito no rascunho. */
final class EscalaDemo {

    /** Tem um período bloqueado que cai em cima dos próprios turnos. */
    static final String INDISPONIVEL = operacao(6);

    private static final String PATIO = "norte-patio";
    private static final int DIAS = 28;

    private final LocalDate hoje;
    private final LocalDate semana;
    private final Map<String, Alocacao> porCelula = new LinkedHashMap<>();

    EscalaDemo(LocalDate hoje, LocalDate semana) {
        this.hoje = hoje;
        this.semana = semana;
    }

    LocalDate rascunho() {
        return semana.plusWeeks(2);
    }

    Collection<Alocacao> turnos() {
        return porCelula.values();
    }

    void preencher(String pessoaId, String postoId, Vaga vaga) {
        semana.minusWeeks(1).datesUntil(semana.minusWeeks(1).plusDays(DIAS)).forEach(dia -> {
            boolean trabalha = vaga.revezamento()
                    ? dia.toEpochDay() % 2 == (vaga.diaPar() ? 0 : 1)
                    : !vaga.folgas().contains(dia.getDayOfWeek().getValue() % 7);
            if (trabalha) {
                colocar(pessoaId, dia, vaga.turno(), postoId);
            }
        });
    }

    void criarConflitos() {
        // Faltas de hoje, para o painel do dia ter o que mostrar em qualquer dia da semana.
        for (String posto : List.of(PATIO, "sul-patio")) {
            turnos().stream()
                    .filter(a -> a.data().equals(hoje)
                            && a.postoId().equals(posto)
                            && a.turnoId().equals("tarde"))
                    .findFirst()
                    .ifPresent(a -> tirar(a.funcionarioId(), hoje));
        }
        LocalDate segunda = rascunho();
        colocar(operacao(1), segunda.plusDays(2), "tarde", PATIO); // tarde na quarta e manhã na quinta
        colocar(operacao(10), segunda.plusDays(1), "manha", PATIO); // porteiro sem habilitação D no pátio
        colocar(operacao(4), segunda.plusDays(3), "manha", PATIO); // sem folga na semana
        colocar(operacao(4), segunda.plusDays(4), "manha", PATIO);
        tirar(operacao(9), segunda.plusDays(4)); // falta cobertura na noite de sexta
        colocar("sul-operacao-02", segunda.plusDays(3), "tarde", "sul-patio");
    }

    List<Atribuicao> turnosDe(Escala escala) {
        return turnos().stream()
                .filter(a -> a.funcionarioId().startsWith(escala.getSetorId() + "-"))
                .filter(a -> !a.data().isBefore(escala.getSemana())
                        && a.data().isBefore(escala.getSemana().plusWeeks(1)))
                .map(a -> new Atribuicao(escala.getId(), a))
                .toList();
    }

    List<PedidoTroca> trocas(Instant agora) {
        LocalDate proxima = semana.plusWeeks(1);
        List<PedidoTroca> pedidos = new ArrayList<>();

        PedidoTroca aceita = PedidoTroca.troca(
                turno(operacao(2), proxima.plusDays(2)), turno(operacao(3), proxima.plusDays(6)), agora);
        aceita.aplicar(AcaoTroca.ACEITAR);
        pedidos.add(aceita);

        // Quem aceitou entra às 6h do dia seguinte: o motor de regras barra a aprovação.
        PedidoTroca barrada = PedidoTroca.oferta(turno(operacao(5), proxima.plusDays(4)), agora);
        barrada.aplicar(AcaoTroca.ACEITAR);
        barrada.assumidaPor(operacao(4));
        pedidos.add(barrada);

        pedidos.add(PedidoTroca.oferta(turno(operacao(8), proxima.plusDays(3)), agora));
        pedidos.add(PedidoTroca.troca(
                turno(operacao(4), proxima.plusDays(6)), turno(operacao(1), proxima.plusDays(4)), agora));
        return pedidos;
    }

    private static String operacao(int numero) {
        return "norte-operacao-%02d".formatted(numero);
    }

    private TurnoGuardado turno(String pessoaId, LocalDate dia) {
        return TurnoGuardado.de(porCelula.get(pessoaId + "|" + dia));
    }

    private void colocar(String pessoaId, LocalDate dia, String turno, String posto) {
        String id = "a-%s-%s".formatted(pessoaId, dia);
        porCelula.put(pessoaId + "|" + dia, new Alocacao(id, pessoaId, dia, turno, posto));
    }

    private void tirar(String pessoaId, LocalDate dia) {
        porCelula.remove(pessoaId + "|" + dia);
    }
}
