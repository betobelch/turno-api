package io.github.betobelch.turno.escala;

import io.github.betobelch.turno.auditoria.AcaoAuditada;
import io.github.betobelch.turno.auditoria.AuditoriaService;
import io.github.betobelch.turno.auditoria.Evento;
import io.github.betobelch.turno.cadastros.Funcionario;
import io.github.betobelch.turno.cadastros.FuncionarioRepository;
import io.github.betobelch.turno.cadastros.ModeloTurno;
import io.github.betobelch.turno.cadastros.ModeloTurnoRepository;
import io.github.betobelch.turno.cadastros.Posto;
import io.github.betobelch.turno.cadastros.PostoRepository;
import io.github.betobelch.turno.cadastros.Setor;
import io.github.betobelch.turno.cadastros.SetorRepository;
import io.github.betobelch.turno.escala.EscalaDtos.AtribuicaoDto;
import io.github.betobelch.turno.regras.dominio.Alocacao;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Escreve no histórico o que mudou na escala, com nomes em vez de ids. */
@Component
public class HistoricoDaEscala {

    private final AuditoriaService auditoria;
    private final FuncionarioRepository funcionarios;
    private final ModeloTurnoRepository modelos;
    private final PostoRepository postos;
    private final SetorRepository setores;

    HistoricoDaEscala(
            AuditoriaService auditoria,
            FuncionarioRepository funcionarios,
            ModeloTurnoRepository modelos,
            PostoRepository postos,
            SetorRepository setores) {
        this.auditoria = auditoria;
        this.funcionarios = funcionarios;
        this.modelos = modelos;
        this.postos = postos;
        this.setores = setores;
    }

    void turnoGravado(String setorId, Alocacao antes, Alocacao depois) {
        String detalhe = descrever(depois);
        if (antes != null) {
            List<String> partes = new ArrayList<>();
            if (!antes.funcionarioId().equals(depois.funcionarioId())) {
                partes.add(nomeDe(antes.funcionarioId()));
            }
            if (!antes.data().equals(depois.data())) {
                partes.add(antes.data().toString());
            }
            partes.add(descrever(antes));
            detalhe = String.join(" · ", partes) + " → " + detalhe;
        }
        auditoria.registrar(new Evento(
                antes == null ? AcaoAuditada.TURNO_ATRIBUIDO : AcaoAuditada.TURNO_ALTERADO,
                setorId,
                nomeDe(depois.funcionarioId()),
                detalhe,
                depois.data(),
                antes == null ? null : AtribuicaoDto.de(antes),
                AtribuicaoDto.de(depois)));
    }

    void turnoRemovido(String setorId, Alocacao antes) {
        auditoria.registrar(new Evento(
                AcaoAuditada.TURNO_REMOVIDO,
                setorId,
                nomeDe(antes.funcionarioId()),
                descrever(antes),
                antes.data(),
                AtribuicaoDto.de(antes),
                null));
    }

    void semanaMudou(Escala escala, EstadoEscala antes) {
        auditoria.registrar(new Evento(
                escala.getEstado() == EstadoEscala.PUBLICADA
                        ? AcaoAuditada.SEMANA_PUBLICADA
                        : AcaoAuditada.SEMANA_FECHADA,
                escala.getSetorId(),
                setores.findById(escala.getSetorId()).map(Setor::getNome).orElse(""),
                "",
                escala.getSemana(),
                Map.of("status", antes),
                Map.of("status", escala.getEstado())));
    }

    public String nomeDe(String funcionarioId) {
        return funcionarios.findById(funcionarioId).map(Funcionario::getNome).orElse("?");
    }

    /** Sigla do turno e posto, por exemplo "M · Portaria". */
    public String descrever(Alocacao a) {
        return modelos.findById(a.turnoId()).map(ModeloTurno::getCodigo).orElse("?")
                + " · "
                + postos.findById(a.postoId()).map(Posto::getNome).orElse("?");
    }
}
