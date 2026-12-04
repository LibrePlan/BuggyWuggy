<!-- source: taskwarrior.md 1051537f8ebe9ec5f0d11eda9219fe7569e804d6 machine -->
# Urgência do TaskWarrior {#taskwarrior-urgency}

BuggyWuggy pode classificar ocorrências da mesma forma que o [TaskWarrior](https://taskwarrior.org) classifica tarefas: cada
ocorrência aberta recebe uma **urgência**, um número que indica quão urgente é, e a
lista de ocorrências pode colocar as mais urgentes primeiro. A urgência é calculada como o TaskWarrior calcula
([TaskWarrior: urgency](https://taskwarrior.org/docs/urgency/)), com as qualidades de uma ocorrência
no BuggyWuggy no lugar das de uma tarefa.

## Conteúdo {#contents}

1. [Onde a urgência é mostrada](#where-the-urgency-is-shown)
2. [Como a urgência é calculada](#how-the-urgency-is-calculated)
3. [Os termos](#the-terms)
4. [Configuração](#configuration)
5. [API](#api)
6. [Diferenças com TaskWarrior](#differences-from-taskwarrior)

## Onde a urgência é mostrada {#where-the-urgency-is-shown}

A lista de ocorrências (**Ocorrências** na barra superior) tem uma coluna **Urgência**. Para colocar as ocorrências mais urgentes primeiro, escolha **Urgência** sob **Ordenar por** (em ordem decrescente). Assim como toda condição de pesquisa, a ordenação faz parte do endereço da página e de um filtro salvo, então um filtro como *minhas ocorrências não resolvidas, por urgência* pode ser salvo e compartilhado.

Na **página da ocorrência**, os detalhes mostram a **Urgência** da ocorrência. Clique no valor para ver como foi calculado, linha por linha, como TaskWarrior's `task info` mostra:

```
Urgency       2.9

    tags    0.9 *    1 =    0.9
    age       1 *    2 =      2
                         ------
                            2.9
```

Cada linha é um termo: o valor da ocorrência para esse termo (seu *fator*), multiplicado pelo *coeficiente* do termo, é a contribuição do termo. Apenas termos que contribuem algo são listados. A urgência é a soma das contribuições.

**Ocorrências resolvidas não têm urgência** (mostradas como `–`): o relatório de TaskWarrior's `next` lista apenas tarefas pendentes. Ao ordenar por urgência, elas aparecem por último.

## Como a urgência é calculada {#how-the-urgency-is-calculated}

A urgência é a soma de termos:

    urgency = Σ factor(term) × coefficient(term)

A maioria dos fatores é 0 ou 1 (a ocorrência possui a qualidade ou não); os fatores para tags, anotações,
data de vencimento e idade variam entre 0 e 1. Os coeficientes vêm do arquivo de configuração, com
os valores padrão do TaskWarrior. Um coeficiente positivo torna as ocorrências com essa qualidade mais urgentes, um
negativo as menos urgentes.

A urgência é calculada quando ela é exibida, então ela muda por si mesma conforme o tempo passa (idade, data de vencimento)
e assim que uma ocorrência muda.

## Os termos {#the-terms}

| Termo | Fator no BuggyWuggy | Coeficiente padrão |
|---|---|---|
| `project` | 1 quando a ocorrência tem pelo menos um componente | 1.0 |
| `active` | 1 quando seu estado está na categoria *Em andamento* | 4.0 |
| `scheduled` | 1 quando tem a legenda `scheduled` | 5.0 |
| `waiting` | 1 quando tem a legenda `waiting` | −3.0 |
| `blocked` | 1 quando uma ocorrência não resolvida *bloqueia* ela | −5.0 |
| `annotations` | seus comentários: 0.8 para um, 0.9 para dois, 1.0 para três ou mais | 1.0 |
| `tags` | suas legendas: 0.8 para uma, 0.9 para duas, 1.0 para três ou mais | 1.0 |
| `due` | sua data de vencimento (veja abaixo) | 12.0 |
| `age` | sua idade em dias dividida por `age-max` (365), no máximo 1.0 | 2.0 |
| `blocking` | 1 quando *bloqueia* uma ocorrência não resolvida | 8.0 |
| `priority <name>` | 1, para a prioridade da ocorrência | Mais alta 8.0, Alta 6.0, Média 3.9, Baixa 1.8, Muito baixa 0.9 |
| `project <KEY>` | 1, para o projeto da ocorrência, quando esse projeto tem um coeficiente | nenhuma |
| `tag <label>` | 1, para cada legenda que tem um coeficiente | `next` 15.0 |

**Data de vencimento.** Como o TaskWarrior, um intervalo de 21 dias é mapeado para 0.2–1.0. Com *dias atrasados* =
agora − a data de vencimento (contado a partir do início desse dia, negativo antes disso):

| Dias atrasados | Fator |
|---|---|
| 7 ou mais (uma semana ou mais atrasada) | 1.0 |
| de −14 a 7 | (dias atrasados + 14) × 0.8 / 21 + 0.2 |
| menos de −14 (mais de duas semanas à frente) | 0.2 |
| nenhuma data de vencimento | 0 |

Assim, uma ocorrência com data de vencimento hoje conta como 0.73 × 12 = 8.8, uma com data de vencimento em duas semanas ou mais para 0.2 × 12 = 2.4.

**Bloqueia.** *Bloqueado* e *bloqueando* usam ligações do tipo **Bloqueia** (veja *Ligando ocorrências* no [Guia do Usuário](user-guide.md#linking-issues)) para ocorrências que não estão resolvidas. Uma vez que a outra ocorrência seja resolvida, a ligação não conta mais.

**A legenda `next`.** Como no TaskWarrior, a legenda `next` adiciona 15.0: uma ocorrência com ela praticamente sempre está no topo. Sua legenda também conta para `tags`.

**Exemplos.**

- Uma ocorrência com um ano de idade e duas legendas: tags 0.9 × 1 + idade 1 × 2 = **2.9**.
- Uma ocorrência com prioridade *Alta*, a legenda `next`, que bloqueia outra e foi criada há 73 dias: tags 0.8 + idade 0.4 + bloqueando 8 + prioridade Alta 6 + legenda próxima 15 = **30.2**.
- Uma ocorrência bloqueada por uma não resolvida, sem prioridade, criada hoje: bloqueada −5 = **−5**.

## Configuração {#configuration}

Os coeficientes são definidos no arquivo de configuração, sob `buggywuggy.taskwarrior.urgency`
(veja *Arquivo de configuração* no [Guia de Instalação](installation.md#configuration-file)).
O modelo que o BuggyWuggy escreve contém todos eles, comentados, com seus valores padrão. Um arquivo
que existia antes dessa versão ainda não os possui; copie a seção do modelo
(`java -jar buggywuggy.jar config-template`). Reinicie o BuggyWuggy após uma alteração.

```yaml
buggywuggy:
  taskwarrior:
    urgency:
      due-coefficient: 12.0          # urgency.due.coefficient
      blocking-coefficient: 8.0      # urgency.blocking.coefficient
      scheduled-coefficient: 5.0     # urgency.scheduled.coefficient
      active-coefficient: 4.0        # urgency.active.coefficient
      age-coefficient: 2.0           # urgency.age.coefficient
      age-max: 365                   # urgency.age.max (days; 0 means the age always counts fully)
      annotations-coefficient: 1.0   # urgency.annotations.coefficient
      tags-coefficient: 1.0          # urgency.tags.coefficient
      project-coefficient: 1.0       # urgency.project.coefficient
      waiting-coefficient: -3.0      # urgency.waiting.coefficient
      blocked-coefficient: -5.0      # urgency.blocked.coefficient
      priority:                      # urgency.uda.priority.<name>.coefficient
        Highest: 8.0
        High: 6.0
        Medium: 3.9
        Low: 1.8
        Lowest: 0.9
      tags:                          # urgency.user.tag.<label>.coefficient
        next: 15.0
      projects: {}                   # urgency.user.project.<KEY>.coefficient, e.g. {SHOP: 5.0}
```

- **Os mapas** `priority`, `tags` e `projects` adicionam aos seus valores padrão: as entradas que você define
  substituem o valor padrão para essa chave, os outros mantêm os seus. Assim, `priority: {High: 7.0}` altera
  apenas *Alto*. Defina um valor para 0 para desativá-lo. Os nomes são correspondidos sem considerar a case.
- **Prioridades** que não estão listadas (por exemplo, uma que um administrador adicionou) contam 0.
- **Variáveis de ambiente** também funcionam, por exemplo
  `BUGGYWUGGY_TASKWARRIOR_URGENCY_DUE_COEFFICIENT=10.0`. Para os mapas, o arquivo é mais fácil.

O conselho do TaskWarrior também se aplica aqui: use a urgência por um tempo antes de alterar qualquer coisa,
altere os coeficientes em passos pequenos (±1.0), e mantenha qualquer termo individual de não dominar os outros.
Definir os coeficientes de prioridade para 1.0 e todos os outros para 0 classifica apenas pela prioridade.

## API {#api}

- `POST /api/v1/issues/search` retorna `urgency` com cada ocorrência (nulo para ocorrências resolvidas),
  e classifica por ela com `"sort": "URGENCY"` (`"direction": "DESC"`, o padrão, coloca as mais
  urgentes primeiro; ocorrências resolvidas sempre vêm por último). Classificar por urgência considera no máximo as
  10.000 ocorrências mais recentemente criadas que correspondem.
- `GET /api/v1/issues/{key}/urgency` retorna a urgência com seus termos:

```json
{
  "key": "SHOP-12",
  "urgency": 2.9,
  "resolved": false,
  "terms": [
    { "name": "tags", "factor": 0.9, "coefficient": 1.0, "urgency": 0.9 },
    { "name": "age", "factor": 1.0, "coefficient": 2.0, "urgency": 2.0 }
  ]
}
```

Ambos apenas mostram ocorrências de projetos que você pode navegar.

## Diferenças em relação ao TaskWarrior {#differences-from-taskwarrior}

BuggyWuggy não possui campos para algumas das qualidades do TaskWarrior; em vez disso, são usadas as seguintes:

| TaskWarrior | BuggyWuggy |
|---|---|
| tags | labels |
| annotations | comments |
| project (a tarefa tem um) | a ocorrência tem um componente; cada ocorrência está em um projeto |
| `urgency.user.project.<name>` | por chave do projeto |
| priority H, M, L | as prioridades pelo nome, com Highest e Lowest adicionados |
| started (ativo) | categoria de estado *In progress* |
| scheduled (uma data agendada no passado) | a legenda `scheduled` |
| waiting (uma data de espera no futuro) | a legenda `waiting` |
| depends | ligações do tipo *Blocks* para ocorrências não resolvidas |
| tarefas concluídas e excluídas | ocorrências resolvidas, sem urgência |

Não suportado: `urgency.inherit`, `urgency.user.keyword.*` e coeficientes para outros
atributos definidos pelo usuário.
