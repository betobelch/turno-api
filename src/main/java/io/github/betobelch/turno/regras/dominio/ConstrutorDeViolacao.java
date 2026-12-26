package io.github.betobelch.turno.regras.dominio;

import java.time.LocalDate;
import java.util.List;

/** Junta os dados opcionais de uma violação sem um construtor de doze argumentos em cada regra. */
final class ConstrutorDeViolacao {

    private final RegraId regra;
    private final Gravidade gravidade;
    private final String pessoaId;
    private final LocalDate data;
    private final String chave;
    private LocalDate outraData;
    private List<String> alocacoes;
    private Long medido;
    private Long limite;
    private List<String> habilidades;

    ConstrutorDeViolacao(RegraId regra, Gravidade gravidade, String pessoaId, ItemDaLinha item, String chave) {
        this.regra = regra;
        this.gravidade = gravidade;
        this.pessoaId = pessoaId;
        this.data = item.data();
        this.chave = regra.codigo() + "|" + pessoaId + "|" + chave;
        this.alocacoes = List.of(item.alocacao().id());
    }

    ConstrutorDeViolacao outraData(LocalDate valor) {
        this.outraData = valor;
        return this;
    }

    ConstrutorDeViolacao alocacoes(List<ItemDaLinha> itens) {
        this.alocacoes = itens.stream().map(i -> i.alocacao().id()).toList();
        return this;
    }

    ConstrutorDeViolacao medida(long valor, long maximoOuMinimo) {
        this.medido = valor;
        this.limite = maximoOuMinimo;
        return this;
    }

    ConstrutorDeViolacao habilidades(List<String> faltantes) {
        this.habilidades = faltantes;
        return this;
    }

    Violacao criar(long excesso, String mensagem) {
        return new Violacao(
                chave,
                regra,
                gravidade,
                pessoaId,
                data,
                outraData,
                alocacoes,
                excesso,
                medido,
                limite,
                habilidades,
                mensagem);
    }
}
