package io.github.betobelch.turno.regras.dominio;

import java.util.List;

/** Uma regra: olha os turnos de uma pessoa, em ordem de início, e devolve os problemas. */
@FunctionalInterface
interface Regra {

    List<Violacao> avaliar(Entrada entrada);

    record Entrada(ContextoRegras contexto, Pessoa pessoa, List<ItemDaLinha> linha, ConfiguracaoRegra configuracao) {

        ConstrutorDeViolacao violacao(ItemDaLinha item, String chave) {
            return new ConstrutorDeViolacao(configuracao.regra(), configuracao.gravidade(), pessoa.id(), item, chave);
        }
    }
}
