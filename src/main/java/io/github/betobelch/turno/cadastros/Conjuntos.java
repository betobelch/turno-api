package io.github.betobelch.turno.cadastros;

import java.util.Collection;
import java.util.Set;

final class Conjuntos {

    private Conjuntos() {}

    /** Troca o conteúdo sem trocar o objeto: o Hibernate grava só a diferença. */
    static <T> void substituir(Set<T> atual, Collection<T> novo) {
        atual.retainAll(novo);
        atual.addAll(novo);
    }
}
