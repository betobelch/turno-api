package io.github.betobelch.turno.trocas.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class EstadoTrocaTest {

    @ParameterizedTest(name = "{0} + {1} = {2}")
    @CsvSource({
        "PEDIDA, ACEITAR, ACEITA",
        "PEDIDA, DECLINAR, RECUSADA_PELO_COLEGA",
        "PEDIDA, CANCELAR, CANCELADA",
        "ACEITA, APROVAR, APROVADA",
        "ACEITA, RECUSAR, RECUSADA",
        "ACEITA, CANCELAR, CANCELADA"
    })
    @DisplayName("segue o fluxo")
    void permitidas(EstadoTroca de, AcaoTroca acao, EstadoTroca para) {
        assertThat(de.depoisDe(acao)).contains(para);
    }

    @ParameterizedTest(name = "{0} + {1}")
    @CsvSource({"PEDIDA, APROVAR", "PEDIDA, RECUSAR", "ACEITA, ACEITAR", "ACEITA, DECLINAR"})
    @DisplayName("não pula etapas nem volta")
    void proibidas(EstadoTroca de, AcaoTroca acao) {
        assertThat(de.depoisDe(acao)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(names = {"APROVADA", "RECUSADA", "RECUSADA_PELO_COLEGA", "CANCELADA"})
    @DisplayName("um pedido encerrado não aceita mais nada")
    void encerradas(EstadoTroca estado) {
        assertThat(estado.aberta()).isFalse();
        for (AcaoTroca acao : AcaoTroca.values()) {
            assertThat(estado.depoisDe(acao)).isEmpty();
        }
    }

    @Test
    @DisplayName("ação do contrato vira a do domínio")
    void codigos() {
        assertThat(AcaoTroca.de("approve")).contains(AcaoTroca.APROVAR);
        assertThat(AcaoTroca.de("explodir")).isEmpty();
    }
}
