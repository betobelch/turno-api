package io.github.betobelch.turno.regras;

import io.github.betobelch.turno.cadastros.Funcionario;
import io.github.betobelch.turno.cadastros.FuncionarioRepository;
import io.github.betobelch.turno.cadastros.Habilidade;
import io.github.betobelch.turno.cadastros.HabilidadeRepository;
import io.github.betobelch.turno.cadastros.ModeloTurno;
import io.github.betobelch.turno.cadastros.ModeloTurnoRepository;
import io.github.betobelch.turno.cadastros.Posto;
import io.github.betobelch.turno.cadastros.PostoRepository;
import io.github.betobelch.turno.cadastros.RegraUnidade;
import io.github.betobelch.turno.cadastros.RegraUnidadeRepository;
import io.github.betobelch.turno.cadastros.Setor;
import io.github.betobelch.turno.cadastros.SetorRepository;
import io.github.betobelch.turno.comum.Calendario;
import io.github.betobelch.turno.regras.dominio.ConfiguracaoRegra;
import io.github.betobelch.turno.regras.dominio.ContextoRegras;
import io.github.betobelch.turno.regras.dominio.MotorDeRegras;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Lê os cadastros e entrega o motor pronto. É a única ponte entre o banco e as regras. */
@Component
public class MontadorDoMotor {

    private final FuncionarioRepository funcionarios;
    private final ModeloTurnoRepository modelos;
    private final PostoRepository postos;
    private final HabilidadeRepository habilidades;
    private final SetorRepository setores;
    private final RegraUnidadeRepository regras;
    private final Calendario calendario;

    MontadorDoMotor(
            FuncionarioRepository funcionarios,
            ModeloTurnoRepository modelos,
            PostoRepository postos,
            HabilidadeRepository habilidades,
            SetorRepository setores,
            RegraUnidadeRepository regras,
            Calendario calendario) {
        this.funcionarios = funcionarios;
        this.modelos = modelos;
        this.postos = postos;
        this.habilidades = habilidades;
        this.setores = setores;
        this.regras = regras;
        this.calendario = calendario;
    }

    public MotorDeRegras para(Collection<String> funcionarioIds) {
        Map<String, List<ConfiguracaoRegra>> porUnidade = regras.findAll().stream()
                .collect(Collectors.groupingBy(
                        RegraUnidade::getUnidadeId,
                        Collectors.mapping(RegraUnidade::configuracao, Collectors.toList())));
        return new MotorDeRegras(new ContextoRegras(
                calendario.fuso(),
                funcionarios.findAllById(funcionarioIds).stream()
                        .map(Funcionario::paraRegras)
                        .toList(),
                modelos.findAll().stream().map(ModeloTurno::horario).toList(),
                postos.findAll().stream().collect(Collectors.toMap(Posto::getId, Posto::getHabilidades)),
                habilidades.findAll().stream().collect(Collectors.toMap(Habilidade::getId, Habilidade::getNome)),
                setores.findAll().stream()
                        .collect(Collectors.toMap(
                                Setor::getId, s -> porUnidade.getOrDefault(s.getUnidadeId(), List.of())))));
    }
}
