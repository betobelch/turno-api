package io.github.betobelch.turno.escala;

import io.github.betobelch.turno.regras.dominio.Alocacao;
import io.github.betobelch.turno.regras.dominio.Troca;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** O que as trocas podem ler e mudar na escala. Sempre dentro da transação de quem chama. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class EscalaDeTrocas {

    private final AtribuicaoRepository atribuicoes;
    private final EscalaRepository escalas;
    private final SemanasService semanas;
    private final LeituraEscalaService leitura;
    private final EntityManager banco;

    EscalaDeTrocas(
            AtribuicaoRepository atribuicoes,
            EscalaRepository escalas,
            SemanasService semanas,
            LeituraEscalaService leitura,
            EntityManager banco) {
        this.atribuicoes = atribuicoes;
        this.escalas = escalas;
        this.semanas = semanas;
        this.leitura = leitura;
        this.banco = banco;
    }

    /** Lê de novo do banco: o que foi carregado antes da trava pode ter mudado. */
    public <T> T recarregar(T entidade) {
        banco.refresh(entidade);
        return entidade;
    }

    public Optional<Alocacao> turno(String id) {
        return atribuicoes.findById(id).map(Atribuicao::alocacao);
    }

    public EstadoEscala estadoDoTurno(String id) {
        return atribuicoes
                .findById(id)
                .flatMap(a -> escalas.findById(a.getEscalaId()))
                .map(Escala::getEstado)
                .orElseThrow();
    }

    public List<Alocacao> aoRedor(Collection<String> pessoas, Collection<Alocacao> turnos) {
        LocalDate de =
                turnos.stream().map(Alocacao::data).min(LocalDate::compareTo).orElseThrow();
        LocalDate ate =
                turnos.stream().map(Alocacao::data).max(LocalDate::compareTo).orElseThrow();
        return leitura.aoRedor(pessoas, de, ate);
    }

    /** Troca os donos e sobe a versão das semanas: quem estava com o quadro aberto fica sabendo. */
    public void aplicar(Troca troca, Collection<Alocacao> turnos) {
        List<Atribuicao> tocadas =
                atribuicoes.findAllById(turnos.stream().map(Alocacao::id).toList());
        Map<String, String> donos =
                troca.aplicar(turnos).stream().collect(Collectors.toMap(Alocacao::id, Alocacao::funcionarioId));
        tocadas.forEach(a -> a.entregarA(donos.get(a.getId())));
        var chaves = semanas.chavesDe(tocadas);
        semanas.registrarAlteracao(chaves, semanas.carregar(chaves));
    }
}
