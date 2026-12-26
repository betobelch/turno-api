<div align="center">

# Turno API

**O servidor do [Turno](https://github.com/betobelch/turno): escalas, regras de descanso, trocas e auditoria, com autorização em cada endpoint.**

![Java](https://img.shields.io/badge/Java_25-437291?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_4-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL_18-4169E1?style=flat-square&logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat-square&logo=docker&logoColor=white)
[![CI](https://github.com/betobelch/turno-api/actions/workflows/ci.yml/badge.svg)](https://github.com/betobelch/turno-api/actions/workflows/ci.yml)
[![Licença MIT](https://img.shields.io/badge/licen%C3%A7a-MIT-blue?style=flat-square)](LICENSE)

🇧🇷 Português · [🇺🇸 English](README.en.md)

</div>

> [!IMPORTANT]
> Os valores das regras são exemplos e **não são orientação jurídica**. Antes de usar em uma operação real, valide cada um com o RH e o jurídico, conforme a legislação e os acordos coletivos da categoria.

## O problema

O Turno nasceu com uma API simulada dentro do navegador. Ela serve para demonstrar, mas não para operar: cada navegador tem os próprios dados, não há senha de verdade e duas pessoas nunca editam a mesma semana. Uma escala real precisa de um lugar que decida quem pode o quê, que regra vale e o que fazer quando dois gestores mexem na mesma segunda-feira.

## A solução

- **Três perfis, conferidos no servidor.** O administrador vê tudo, o gestor só os próprios setores e o funcionário só a escala publicada do setor dele e as próprias trocas.
- **Motor de regras em Java puro**, com os mesmos casos de teste do motor em TypeScript. Cada unidade escolhe o valor de cada regra e se ela bloqueia ou alerta.
- **Conflito entre gestores vira 409 com explicação:** quem mudou a semana e quando. Nada é sobrescrito em silêncio.
- **Trocas** com estados definidos. A aprovação confere as regras das duas pessoas e muda a escala na mesma transação.
- **Cobertura da semana, painel do dia e relatório de horas** em JSON e CSV, no fuso da operação.
- **Auditoria** de quem fez o quê, com os valores de antes e de depois.

## Tecnologias

- **Java 25** e **Spring Boot 4**: Web, Data JPA, Security com JWT, Validation e Actuator.
- **PostgreSQL 18** e **Flyway**. O Hibernate só confere o esquema.
- **springdoc** para o Swagger.
- **JUnit**, **AssertJ**, **Testcontainers** e **ArchUnit**. **JaCoCo**, **Spotless** e **Checkstyle** no build.
- **Docker** e **GitHub Actions**.

### Arquitetura

```mermaid
flowchart LR
  A[Angular] -->|JWT| S[Segurança]
  S --> C[Controllers e DTOs]
  C --> V[Serviços: transação e alcance]
  V --> D[Domínio: regras, trocas, cobertura]
  V --> R[Repositórios]
  V --> H[Auditoria]
  R --> P[(PostgreSQL)]
  H --> P
```

```text
src/main/java/.../turno/
  auth/        entrada, tokens e perfis
  cadastros/   unidades, setores, postos, habilidades, funcionários, turnos, necessidades e regras
  escala/      semanas, gravação em lote, publicação e cobertura
  regras/      ponte entre o banco e o motor
    dominio/   o motor, sem Spring nem JPA
  trocas/      pedidos e a máquina de estados
  painel/      agora, próximo turno, faltas e horas
  auditoria/   registro e consulta
  comum/       erros, correlação, fuso e configuração
  demo/        empresa fictícia
```

O ArchUnit garante que os pacotes `dominio` não conhecem Spring, Jakarta, Hibernate nem Jackson, e que nenhum controller usa entidades.

### Decisões técnicas

- **JWT curto e renovação de uso único.** O token de acesso vale 15 minutos e não é consultado no banco. O de renovação vale 7 dias, é trocado a cada uso e só o resumo dele é guardado. Se um já usado reaparece, a sessão inteira cai.
- **Concorrência otimista por semana e setor.** Quem grava diz a versão que estava vendo. Só o `@Version` não bastaria: ele protege durante a transação, não durante os minutos em que a tela ficou aberta. A mesma gravação reenviada, quando a resposta se perde, é aceita sem duplicar.
- **O servidor é a fonte da verdade.** O front-end calcula as regras para responder na hora, e o servidor confere tudo de novo. Em rascunho, um bloqueio é gravado e vira pendência; em semana publicada, a gravação é recusada.
- **Só o que a mudança piora é acusado.** Assim dá para consertar aos poucos uma escala que já tem problemas.
- **Instantes em UTC, regras no fuso da operação.** O turno é data e hora de parede. O descanso é calculado em tempo real, então uma noite de mudança de horário tem uma hora a mais ou a menos.
- **"Atravessa a meia-noite" não é um campo.** Um turno que termina antes ou na mesma hora em que começa termina no dia seguinte. Guardar as duas coisas permitiria que se contradissessem.
- **Domínio em português, contrato em inglês.** O contrato já existia no front-end. Os enums fazem a tradução.
- **Motivo de afastamento é recusado.** Uma indisponibilidade tem começo e fim. Qualquer campo desconhecido devolve 400.

### Contrato

O contrato está em [docs/openapi.yaml](docs/openapi.yaml), igual ao do front-end. Um teste compara rotas, parâmetros, campos e valores com o que o código publica. Trocar o simulador por um servidor pediu a versão 2.0.0:

| O que mudou | Por quê |
| --- | --- |
| `POST /auth/login` recebe e-mail e senha e devolve também o token de renovação. Novos `/auth/refresh` e `/auth/logout` | Sessão de verdade |
| `sectorIds` no usuário | Um gestor pode ter mais de um setor |
| `version` nas semanas; `weeks` em `/schedule/changes`, `/publish` e `/close`, que agora devolvem as semanas gravadas | Concorrência otimista |
| Novos `/schedule/validate`, `/schedule/issues` e `/schedule/coverage` | Regras no servidor |
| Novos `/today`, `/reports/hours` e `/reports/hours.csv` | Painel e relatório |
| Listas com filtros, ordenação e páginas em todos os cadastros | Volume |
| Erros em ProblemDetail, com `code`, campos inválidos e violações | Um formato só |
| `before` e `after` na auditoria | Rastreio |

As contas de demonstração e a restauração dos dados existem só no simulador, marcadas com `x-so-no`.

## Resultado

- **127 testes**: 59 unitários e de arquitetura e 68 de integração sobre um PostgreSQL real.
- **Cobertura:** 100% das linhas e 96% dos ramos nos pacotes de domínio; 96% das linhas no projeto. O build falha abaixo de 80% no domínio.
- **O Turno em Angular funciona com ela** trocando só a configuração de ambiente. Cinco testes no navegador cobrem entrada, renovação do token, validação durante o arraste e o conflito entre dois usuários.
- **Os testes no navegador acharam um erro que os da API não viam:** o CORS estava configurado, mas o Spring Security não o usava. Hoje há um teste para isso.
- **O teste de contrato achou outro:** a API anunciava a sobreposição de turnos como regra configurável, e ela sempre bloqueia.

## Como rodar

### Com Docker

```bash
docker compose up --build
```

Sobe a API e o PostgreSQL com a empresa de demonstração.

- API: `http://localhost:8080/api`
- Swagger: `http://localhost:8080/swagger-ui`
- Saúde: `http://localhost:8080/actuator/health`

As semanas são criadas em torno do dia da primeira carga. Para refazê-las, `docker compose down -v`.

### Usuários da demonstração

A senha de todos é `turno-demo`. Ela só existe no perfil `demo`.

| Perfil | E-mail | Alcance |
| --- | --- | --- |
| Administrador | `admin@turno.example` | Tudo |
| Gestora | `gestora.norte@turno.example` | Operação da Garagem Norte |
| Gestora | `gestora.sul@turno.example` | Operação e manutenção da Garagem Sul |
| Funcionário | `caio.nogueira@turno.example` | A própria escala. Os 40 funcionários seguem `nome.sobrenome` |

### Com o front-end

No repositório do [Turno](https://github.com/betobelch/turno):

```bash
npm install
npm run start:api   # http://localhost:4200, usando http://localhost:8080/api
```

O comando usa `src/environments/environment.api.ts`, com `useMockApi: false` e a `apiUrl`. O `npm start` continua com a API simulada.

### Requisições prontas

[docs/turno-api.http](docs/turno-api.http) abre no VS Code com a extensão REST Client e percorre entrada, escala, trocas e relatórios.

### Desenvolvimento

Requer JDK 25. O Maven vem no projeto.

```bash
./mvnw verify            # formatação, estilo, testes e cobertura
./mvnw spotless:apply    # formata o código
```

Os testes de integração sobem um PostgreSQL com o Testcontainers. Sem Docker, aponte `TESTES_DB_URL` para um banco **descartável**, com usuário e senha `turno`: os testes apagam os dados dele.

### Configuração

| Variável | Uso |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `dev` (padrão), `demo` ou `prod` |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexão com o PostgreSQL |
| `JWT_SECRET` | Segredo da assinatura, com 32 caracteres ou mais. Sem valor padrão fora do perfil `demo`, que sorteia um a cada partida |
| `JWT_DURACAO`, `JWT_RENOVACAO` | Validade dos tokens: `15m` e `7d` |
| `CORS_ORIGINS` | Endereços do front-end, separados por vírgula |
| `TURNO_FUSO` | `America/Sao_Paulo` |
| `SWAGGER_ENABLED` | Liga o Swagger no perfil `prod` |

## Limitações

- **Não há cadastro de usuários nem recuperação de senha.** As contas vêm da carga de demonstração.
- **Não há limite de tentativas de entrada.** Em produção, ele precisa existir na borda ou aqui.
- Mudar o perfil ou os setores de alguém só vale quando o token de acesso vence, em até 15 minutos.
- A concorrência otimista cobre a escala. Nos cadastros, vale a última gravação.
- Alterar o horário de um modelo de turno muda também as semanas passadas que o usam.
- As horas noturnas são de relógio, sem a hora noturna reduzida e sem descontar o intervalo.
- Duplicar uma aba do navegador copia o token de renovação. Quando as duas abas o usarem, a sessão cai.

**Próximas versões:** gestão de usuários, limite de tentativas, notificações e geração automática de escala.

## Licença

[MIT](LICENSE). Empresa, pessoas e escalas são fictícias.

---

Feito por **Roberto Belchior** · [Bit & Traço](https://any.bittracos.workers.dev)
