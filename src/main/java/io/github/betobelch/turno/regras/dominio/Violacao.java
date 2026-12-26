package io.github.betobelch.turno.regras.dominio;

import java.time.LocalDate;
import java.util.List;

/**
 * Um problema apontado pelo motor.
 *
 * @param chave identifica o mesmo problema antes e depois de uma mudança
 * @param excesso quanto passou do limite; serve para saber se uma mudança piora o problema
 * @param medido minutos ou dias medidos, e {@code limite} na mesma unidade; nulos quando não se aplicam
 */
public record Violacao(
        String chave,
        RegraId regra,
        Gravidade gravidade,
        String funcionarioId,
        LocalDate data,
        LocalDate outraData,
        List<String> alocacoes,
        long excesso,
        Long medido,
        Long limite,
        List<String> habilidadesFaltantes,
        String mensagem) {

    public boolean bloqueia() {
        return gravidade == Gravidade.BLOQUEIA;
    }
}
