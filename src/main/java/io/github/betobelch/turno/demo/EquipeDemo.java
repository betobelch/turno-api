package io.github.betobelch.turno.demo;

import java.util.List;

/** Quem trabalha na empresa fictícia. Os nomes são inventados: qualquer semelhança é coincidência. */
final class EquipeDemo {

    /**
     * @param folgas dias da semana, 0 é domingo; vazio para quem trabalha dia sim, dia não
     * @param diaPar em que dias trabalha quem faz 12x36
     */
    record Vaga(
            String cargo, String posto, String turno, List<Integer> folgas, boolean diaPar, List<String> habilidades) {

        boolean revezamento() {
            return folgas.isEmpty();
        }
    }

    static final List<Vaga> OPERACAO = List.of(
            vaga("Manobrista", "patio", "manha", List.of(6, 0), "cnh-d", "socorros"),
            vaga("Manobrista", "patio", "manha", List.of(0, 1), "cnh-d"),
            vaga("Manobrista", "patio", "manha", List.of(2, 3), "cnh-d"),
            vaga("Fiscal de pátio", "patio", "manha", List.of(4, 5), "cnh-d", "socorros"),
            vaga("Manobrista", "patio", "tarde", List.of(0, 1), "cnh-d"),
            vaga("Manobrista", "patio", "tarde", List.of(2, 3), "cnh-d"),
            vaga("Fiscal de pátio", "patio", "tarde", List.of(5, 6), "cnh-d", "socorros"),
            vaga("Manobrista", "patio", "noite", List.of(5, 6), "cnh-d"),
            vaga("Fiscal de pátio", "patio", "noite", List.of(2, 3), "cnh-d"),
            vaga("Porteiro", "portaria", "manha", List.of(6, 0)),
            new Vaga("Porteiro", "portaria", "plantao", List.of(), true, List.of("socorros")),
            new Vaga("Porteiro", "portaria", "plantao", List.of(), false, List.of()));

    static final List<Vaga> MANUTENCAO = List.of(
            vaga("Mecânico", "oficina", "manha", List.of(6, 0), "diesel", "eletrica"),
            vaga("Mecânico", "oficina", "manha", List.of(0, 1), "diesel"),
            vaga("Mecânico", "oficina", "tarde", List.of(6, 0), "diesel"),
            vaga("Mecânico", "oficina", "tarde", List.of(0, 1), "diesel", "socorros"),
            vaga("Mecânico", "oficina", "noite", List.of(6, 0), "diesel", "eletrica"),
            vaga("Auxiliar de limpeza", "lavagem", "tarde", List.of(6, 0)),
            vaga("Auxiliar de limpeza", "lavagem", "tarde", List.of(2, 3)),
            vaga("Auxiliar de limpeza", "lavagem", "noite", List.of(0, 1), "socorros"));

    static final List<String> NOMES = List.of(
            "Caio Nogueira",
            "Lívia Prado",
            "Davi Quintela",
            "Rosana Freire",
            "Emanuel Brito",
            "Tainá Morais",
            "Joel Sampaio",
            "Bruna Vidigal",
            "Ítalo Ramos",
            "Neusa Coutinho",
            "Wagner Lira",
            "Dalva Meireles",
            "Renan Pacheco",
            "Sílvia Arruda",
            "Otto Farias",
            "Kelly Bastos",
            "Murilo Seixas",
            "Jandira Lopes",
            "Breno Tavares",
            "Célia Monteiro",
            "Yuri Castanho",
            "Marta Valadares",
            "Ivo Peixoto",
            "Raíssa Dantas",
            "Gilson Amaral",
            "Noêmia Reis",
            "Danilo Fontes",
            "Patrícia Luz",
            "Edson Carvalhal",
            "Luana Siqueira",
            "Tadeu Rocha",
            "Vânia Queiroz",
            "Igor Benevides",
            "Sueli Matos",
            "Alan Portela",
            "Cíntia Garrido",
            "Heitor Nunes",
            "Zilda Moreno",
            "Fábio Leal",
            "Inês Alencar");

    private EquipeDemo() {}

    private static Vaga vaga(String cargo, String posto, String turno, List<Integer> folgas, String... habilidades) {
        return new Vaga(cargo, posto, turno, folgas, false, List.of(habilidades));
    }
}
