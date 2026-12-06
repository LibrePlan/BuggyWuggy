<!-- source: user-guide.md 3df722c5cee389322e46abd3e2fc6c5418106c0c machine -->
# Guia do Usuário do BuggyWuggy {#buggywuggy-user-guide}

O BuggyWuggy é um rastreador de ocorrências: um lugar onde uma equipe registra, discute e acompanha bugs,
tarefas e outros tipos de trabalho. Se você já usou o Jira, a maioria das funcionalidades lhe parecerá familiar.

> O BuggyWuggy está em fase inicial de desenvolvimento. Este guia descreve o que funciona hoje. Funcionalidades que
> ainda não estão disponíveis estão listadas no final.

## Conteúdo {#contents}

1. [Conceitos](#concepts)
2. [Entrando e saindo](#logging-in-and-out)
3. [Navegando](#finding-your-way-around)
4. [Projetos](#projects)
5. [Criando uma ocorrência](#creating-an-issue)
6. [Página da ocorrência](#the-issue-page)
7. [Trabalhando em uma ocorrência](#working-on-an-issue)
8. [Subtarefas e épicos](#sub-tasks-and-epics)
9. [Comentários](#comments)
10. [Rastreamento de tempo](#time-tracking)
11. [Formatando texto com Markdown](#formatting-text-with-markdown)
12. [Anexos](#attachments)
13. [Ligando ocorrências](#linking-issues)
14. [Acompanhando ocorrências](#watching-issues)
15. [Ocorrências com acesso restrito](#restricted-issues)
16. [Testes](#tests)
17. [Processos](#processes)
18. [Buscando por ocorrências](#searching-for-issues)
19. [A placa](#the-board)
20. [Filtros salvos](#saved-filters)
21. [Exportando e imprimindo](#exporting-and-printing)
22. [Seu perfil](#your-profile)
23. [Notificações por e-mail](#e-mail-notifications)
24. [Configurações do projeto](#project-settings)
25. [Permissões: por que não posso…?](#permissions-why-cant-i)
26. [Enviando feedback aos desenvolvedores](#sending-feedback-to-the-developers)
27. [Não disponível ainda](#not-available-yet)

## Conceitos {#concepts}

| Termo | Significado |
|---|---|
| **Projeto** | Uma coleção de ocorrências, por exemplo um produto ou equipe. Cada projeto tem uma **chave** curta, como `BUG`. |
| **Ocorrência** | Uma unidade de trabalho: um bug, uma tarefa, uma história… Cada ocorrência tem uma **chave** composta pela chave do projeto e um número, por exemplo `BUG-12`. |
| **Tipo de ocorrência** | O tipo de ocorrência: **Épico**, **História**, **Funcionalidade** (uma nova capacidade ou melhoria), **Tarefa**, **Bug** ou **Subtarefa**. |
| **Estado** | Onde a ocorrência está em sua vida: **Aberta**, **Em andamento**, **Reaberta**, **Resolvida** ou **Fechada**. |
| **Resolução** | *Por que* uma ocorrência foi concluída: **Corrigida**, **Não será corrigida**, **Duplicada**, **Não pode ser reproduzida** ou **Feita**. Uma ocorrência sem resolução está *não resolvida*. |
| **Prioridade** | Quão importante a ocorrência é: **Máxima**, **Alta**, **Média** (padrão), **Baixa**, **Mínima**. |
| **Atribuída a** | A pessoa que trabalha na ocorrência. |
| **Autor da ocorrência** | A pessoa que reportou a ocorrência (normalmente quem a criou). |
| **Acompanhar** | Alguém que segue uma ocorrência. |
| **Funções do projeto** | Uma função como *Desenvolvedores* ou *Gestores orçamentais*. As funções são as mesmas em cada projeto, mas quem tem uma função é definido por projeto. |
| **Esquema de permissão** | Diz, por permissão, quais funções (ou grupos, usuários…) a possuem. Um esquema pertence a um **projeto**, não a uma pessoa: cada projeto usa um esquema, e vários projetos podem compartilhá-lo. |
| **Legendas, componentes, versões** | Formas opcionais de agrupar ocorrências. As legendas são palavras livres; componentes (partes do produto) e versões são definidas por projeto pelos seus administradores. |

## Entrando e saindo do sistema {#logging-in-and-out}

Abra o BuggyWuggy no seu navegador e entre com o nome de usuário e senha fornecidos pelo seu administrador.
Se você tentar abrir uma página enquanto não está logado, será redirecionado para essa página imediatamente
após o login.

Para sair, clique no seu nome no canto superior direito e escolha **Sair**. Uma sessão de login permanece
válida por um número de horas de inatividade (8 por padrão); após esse período, você será solicitado a
entrar novamente.

Após vários tentativas de login falhadas, o login será bloqueado por um tempo. Aguarde 15 minutos ou
peça ao seu administrador para redefinir sua senha.

### Autenticação de dois fatores {#two-factor-login}

Seu administrador pode fazer com que o BuggyWuggy solicite um segundo fator: após sua senha, um código de 6 dígitos de um aplicativo de autenticador no seu telefone, como Aegis, FreeOTP, Google Authenticator ou Microsoft Authenticator.

Na primeira vez, o BuggyWuggy mostra um assistente:

1. **Scan**: digitalize o código QR com o aplicativo. Se não puder, digite a chave abaixo dele no aplicativo.
2. **Verify**: insira o código que o aplicativo exibe agora para o BuggyWuggy.
3. **Códigos de recuperação**: salve os 10 códigos de recuperação (**Copiar** ou **Baixar**) em algum lugar seguro, não no seu telefone. Cada um permite que você faça login uma vez quando não tiver seu telefone. Eles são exibidos apenas uma vez.

Depois disso, cada login pede o código atual do aplicativo. Em vez disso, você pode inserir um código de recuperação; o BuggyWuggy então informa quantos você tem restantes. Perdeu seu telefone ou usou todos os seus códigos de recuperação? Peça ao seu administrador para redefinir sua autenticação de dois fatores: você então passará pelo assistente novamente na próxima vez que fizer login.

## Encontrando seu caminho {#finding-your-way-around}

A barra no topo de cada página contém:

- **BuggyWuggy** (o logotipo): volta para a página inicial.
- **Projetos**: todos os projetos que você pode ver.
- **Ocorrências**: a página de pesquisa, aberta com as ocorrências atribuídas a você que ainda não estão resolvidas.
- **A caixa de pesquisa**: digite uma chave de ocorrência, como `BUG-12`, e pressione Enter para abrir essa ocorrência imediatamente. Digite qualquer outra coisa para pesquisar por ela.
- **Administração**: apenas para administradores de BuggyWuggy; veja a
  [Guia de Instalação](installation.md#administration).
- **Ajuda**: este guia do usuário, o guia do administrador (para administradores), a licença de
  BuggyWuggy (GNU AGPL) e **Sobre BuggyWuggy**: a versão, onde obter o código-fonte e se esta instalação suporta o projeto, e
  [**Enviar feedback**](#sending-feedback-to-the-developers) e
  [**Suporte e formação**](#support-and-training). Cada um abre em uma nova aba. O
  campo de pesquisa no topo (pressione **/** para ir até ele) lista as seções que
  contêm todas as palavras que você digita e marca cada ocorrência no texto; **Enter**
  e **Shift+Enter** vão para a próxima e anterior, respectivamente.
- **Seu nome**: o menu com **Perfil** e **Sair**.

Cada ocorrência e cada pesquisa tem seu próprio endereço (URL). Você pode marcá-lo como favorito ou enviá-lo a
um colega.

## Projetos {#projects}

**Projetos** lista os projetos aos quais você tem acesso. Use o campo de pesquisa para encontrar um projeto por
nome ou chave, e clique em um projeto para abri-lo. **Board**, à direita de cada projeto, abre sua
[placa](#the-board).

Uma página de projeto mostra o nome, a chave, o responsável e a descrição do projeto, e suas ocorrências com as
mais recentemente atualizadas primeiro. Aqui você pode:

- **Criar ocorrência**: criar uma nova ocorrência neste projeto.
- **Placa**: abrir a [placa](#the-board) do projeto.
- **Pesquisar ocorrências**: abrir a página de pesquisa para este projeto, mostrando suas ocorrências não resolvidas.
- **Configuração do projeto**: apenas para administradores de projeto; veja [Configuração do projeto](#project-settings).

### Criar um projeto {#creating-a-project}

Se você tem permissão para criar projetos (por padrão, apenas administradores), a página **Projetos** tem um botão **Criar um projeto**. Insira:

- **Nome**: por exemplo *Portal do Cliente*.
- **Chave**: 2–10 caracteres; começa com uma letra, depois letras, dígitos ou `_`. O BuggyWuggy sugere uma chave com base no nome (*Portal do Cliente* → `CP`), que você pode alterar. A chave torna-se parte de cada chave de ocorrência, então mantenha-a curta.
- **Descrição** (opcional).

Você se torna o responsável pelo projeto.

## Criando uma ocorrência {#creating-an-issue}

Escolha **Criar ocorrência** na página do projeto. Preencha:

| Campo | |
|---|---|
| **Tipo** | Obrigatório. Tarefa está pré-selecionada. |
| **Épico** | Para uma história, funcionalidade, tarefa ou bug: o épico ao qual pertence. Opcional; também pode ser definido posteriormente ([Alterando o tipo ou o principal](#changing-the-type-or-parent)). |
| **Resumo** | Obrigatório. Uma linha que diz sobre o que a ocorrência é. |
| **Descrição** | Detalhes: passos para reproduzir, comportamento esperado e real, contexto. |
| **Prioridade** | Média, a menos que você escolha outra opção. |
| **Atribuída a** | Apenas mostrado se você puder atribuir ocorrências. Deixe em branco para deixar a ocorrência sem atribuição. |
| **Rótulos** | Palavras livres sem espaços. Pressione Enter, espaço ou vírgula após cada rótulo. |
| **Componentes**, **Corrigir versões** | Apenas mostrado quando o projeto tiver esses campos. |
| **Data de vencimento** | Opcional. |

Escolha **Criar**. A nova ocorrência abre com o estado **Aberta**. Você e o autor da ocorrência a acompanham automaticamente.

## A página da ocorrência {#the-issue-page}

A página da ocorrência mostra:

- **Breadcrumbs** no topo: projeto, a ocorrência principal (para subtarefas e ocorrências em um épico),
  e a chave da ocorrência.
- O **resumo** como título.
- **Botões de ação**: Editar, etapas do fluxo de trabalho como *Iniciar progresso*, Acompanhar, Mover, e mais.
  A maioria dos botões só é mostrada quando você pode usá-los. **Mover** sempre é mostrado; quando não
  pode ser usado, ele está desativado, e o **?** ao lado dele explica o motivo.
- **Descrição**.
- **Subtarefas** ou **Ocorrências neste épico**, se houverem.
- **Anexos**.
- **Ocorrências relacionadas**.
- **Ligações externas**, tais como os pedidos de pull que se referem a uma ocorrência importada.
- **Comentários** e **Histórico**.
- À direita, os **detalhes**: estado e resolução, tipo, prioridade, atribuída a, autor da ocorrência,
  legendas, componentes, versões, data de vencimento, a *urgência* do TaskWarrior (clique para ver como ela é
  calculada, veja [urgência do TaskWarrior](taskwarrior.md)), e quando a ocorrência foi criada, atualizada pela última vez e
  resolvida. Para uma ocorrência importada de outro rastreador, *Importada de* mostra de onde
  ela veio, tais como `forgejo/website#12`, com um link para a original.

A guia **Histórico** lista todas as alterações feitas à ocorrência: quem alterou qual campo, quando,
de que valor para qual (valor antigo → novo valor). Isso inclui alterações de estado, ligações e anexos.
Para legendas, componentes e versões, mostra os valores adicionados (**+**, verde) e removidos
(**−**, vermelho). Ocorrências relacionadas, a ocorrência principal e ligações a outros rastreadores podem ser clicadas; textos longos
tais como descrições são cortados após algumas linhas, com **Mostrar mais** para ler tudo. O histórico não pode ser editado.

As chaves das ocorrências continuam funcionando quando a chave do projeto muda: `OLD-12` então leva você a `NEW-12`.

**Ocorrências importadas** mantêm seus autores e datas originais, e seu histórico do outro
rastreador. Elas recebem um novo número no projeto; o número original é mostrado como *Importada de*
e no histórico. Pessoas que não têm uma conta no BuggyWuggy são mostradas pelo nome, de uma
conta *placeholder* que não pode fazer login. Sub-ocorrências do GitHub tornam-se subtarefas (um nível
profundo) ou ligações *relaciona-se a*.

## Trabalhando em uma ocorrência {#working-on-an-issue}

### Editando {#editing}

Escolha **Editar** para alterar o resumo, descrição, prioridade, legendas, componentes, versões afetadas, versões de correção e data de vencimento. Escolha **Salvar**. Apenas os campos que você realmente alterou são salvos e registrados no histórico.

Se alguém alterou a ocorrência enquanto você estava editando, sua alteração não será salva. Você verá a mensagem *Alterada por outra pessoa*, e a página mostrará a versão mais recente. Faça sua alteração novamente. Dessa forma, ninguém sobrescreverá acidentalmente o trabalho de outra pessoa.

### Atribuição {#assigning}

Se você puder atribuir ocorrências, o campo **Atribuída a** à direita é um menu suspenso. Digite parte de um
nome para pesquisar e escolha uma pessoa ou **Sem atribuição**. A alteração é salva imediatamente. Apenas
pessoas que podem trabalhar em ocorrências no projeto (por padrão os *Desenvolvedores* e *Administradores*
do projeto) podem ser atribuídas.

### Atribuir a um grupo {#assigning-to-a-group}

Uma ocorrência também pode ser atribuída a um **grupo**, como *Suporte* ou *Segunda linha*, quando ainda não importa quem a pegue. A ocorrência então aguarda na **fila** do grupo até que um dos seus membros a tome. Escolha o grupo no campo **Grupo responsável** à direita, ou quando você criar a ocorrência. Apenas grupos com pelo menos um membro que possa ser atribuído ocorrências no projeto podem ser escolhidos, e você precisa da mesma permissão para atribuir.

Uma ocorrência com um grupo está em um dos três estados:

| Atribuída a | Grupo responsável | Significado |
|---|---|---|
| uma pessoa | — | Uma ocorrência atribuída normalmente. |
| — | um grupo | Na fila: cada membro do grupo vê a ocorrência sob **À espera nos meus grupos** e recebe e-mails sobre ela. |
| uma pessoa | um grupo | Tomada: esse membro trabalha nela; o grupo permanece, então ela pode voltar para a fila. |

- **Take** (sob os campos à direita) torna você o responsável. Você pode tomar uma ocorrência quando for um membro do grupo *e* puder ser atribuído ocorrências no projeto. Caso contrário, o botão está desativado, com um **?** que explica o motivo.
- **Back to *group*** (Liberação) remove o responsável, então a ocorrência aguarda novamente na fila. O responsável pode fazer isso, e qualquer pessoa que possa atribuir ocorrências.
- Take e Release aparecem no **Histórico** da ocorrência, assim como qualquer mudança no responsável.
- **Minhas ocorrências** (o link **Ocorrências** no topo) mostra as ocorrências *À espera nos meus grupos* abaixo das suas próprias ocorrências. **Filtros** tem a mesma pesquisa como atalho.
- Quando um grupo é excluído, suas ocorrências saem da fila (com uma entrada no histórico); uma ocorrência que um membro já havia tomado permanece com esse membro. Um membro que deixa o grupo mantém as ocorrências que tomou.
- Quando uma ocorrência se move para outro projeto onde ninguém no grupo pode ser atribuído ocorrências, ela sai da fila do grupo; o diálogo de movimento informa isso com antecedência.

### Navegando pelo fluxo de trabalho {#moving-through-the-workflow}

Os botões do fluxo de trabalho movem a ocorrência para outro estado:

| Botão | De | Para |
|---|---|---|
| **Iniciar Progresso** | Aberta, Reaberta | Em Andamento |
| **Parar Progresso** | Em Andamento | Aberta |
| **Resolver Ocorrência** | Aberta, Em Andamento, Reaberta | Resolvida |
| **Fechar Ocorrência** | Aberta, Em Andamento, Reaberta, Resolvida | Fechada |
| **Reabrir Ocorrência** | Resolvida, Fechada | Reaberta |

Quando você resolve ou fecha uma ocorrência, o BuggyWuggy pede a **resolução** (Feito está
pré-selecionado). Quando uma ocorrência é reaberta, sua resolução é limpa, então ela conta como não resolvida
novamente. Ocorrências resolvidas são mostradas com sua chave riscada em listas de ocorrências.

### Mover uma ocorrência para outro projeto {#moving-an-issue-to-another-project}

Escolha **Mover** para levar uma ocorrência para outro projeto, por exemplo, quando ela foi reportada no lugar errado. Escolha o projeto; o diálogo mostra quais mudanças ocorrem no caminho, e **Mover** move a ocorrência.

- A ocorrência recebe uma **nova chave** no outro projeto (`BUG-12` se torna, digamos, `SUP-48`). Ela mantém
  seus comentários, anexos, histórico, links, visualizadores, autor da ocorrência e prioridade. Os estados compartilhados permanecem os mesmos. Um [estado personalizado](#custom-statuses) pertence ao projeto de origem, então a ocorrência assume o estado inicial do fluxo de trabalho do destino (normalmente *Aberta*). O diálogo de movimento prevê a mudança, e o histórico da ocorrência registra isso.
- No seu lugar antigo fica uma **ocorrência fechada com a antiga chave**, o mesmo resumo e resolução
  *Movida*. Ela tem um comentário *Movida para SUP-48.*, um link *movida para*, e uma notificação no topo, então os links e favoritos antigos ainda levam à ocorrência. Esta ocorrência está fechada para sempre: não pode ser reaberta ou movida novamente. *Movida* não é oferecida como uma resolução quando você resolve uma ocorrência por si mesmo.
- **Componentes e versões** são mantidos quando o outro projeto tem um com o mesmo nome;
  caso contrário, eles são removidos. O **atribuído a** é mantido quando eles podem ser atribuídos a ocorrências no outro projeto; caso contrário, a ocorrência se torna não atribuída. Uma ocorrência em um **épico** deixa o épico.
- Os visualizadores da ocorrência recebem uma notificação sobre o movimento.
- Para uma ocorrência que veio **por e-mail**, respostas por e-mail agora passam pela caixa de correio do novo projeto; quando esse projeto não tem caixa de correio, elas continuam passando pela antiga. Respostas a e-mails mais antigos, com a antiga chave no seu assunto, ainda chegam à ocorrência. O diálogo diz qual caixa de correio é usada.

Não todas as ocorrências podem ser movidas. O botão **Mover** então fica cinza; aponte para o **?** ao lado
dele para ver por quê, ou clique nele para vir aqui:

- Uma ocorrência que já foi **movida** (a ocorrência fechada com a antiga chave) não pode ser movida.
- **Épicos** não podem ser movidos, nem **subtarefas**, nem ocorrências que **possuem subtarefas**: um principal e seus filhos sempre estão no mesmo projeto.
- Você precisa ter o direito de **excluir ocorrências** no projeto em que a ocorrência está (por padrão
  *Administradores* do projeto), e de **criar ocorrências** no projeto para o qual ela vai. Apenas
  tais projetos são oferecidos.
- Ocorrências em um projeto **arquivado** não podem ser movidas, e projetos arquivados não são oferecidos.

### Excluir {#deleting}

Se você puder excluir ocorrências, o menu **⋯** ao lado dos botões de ação tem **Excluir**. Excluir
não pode ser desfeito:

- Excluir uma ocorrência também exclui suas subtarefas.
- Excluir um épico mantém as ocorrências dentro dele; elas simplesmente não pertencem mais a um épico.

## Subtarefas e épicos {#sub-tasks-and-epics}

Ocorrências podem ser organizadas em três níveis:

```
Epic                  – a large piece of work
 └── Story, Feature, Task, Bug – a standard issue
      └── Sub-task    – a small step of a standard issue
```

- Em uma **ocorrência padrão**, escolha **Criar subtarefa** para dividir o trabalho em etapas.
- Em um **épico**, escolha **Adicionar uma ocorrência ao épico** para criar uma história, funcionalidade, tarefa ou bug dentro dele.

As crianças são listadas na página do principal com seu estado, e o principal é mostrado
nos breadcrumbs de cada criança.

Quando você cria uma história, funcionalidade, tarefa ou bug com **Criar ocorrência**, você pode escolher seu
**Épico** imediatamente.

### Alterando o tipo ou o pai {#changing-the-type-or-parent}

Uma ocorrência que deveria ter sido uma subtarefa, ou deveria estar em um épico, pode ser corrigida depois. Escolha **Tipo ou pai** na ocorrência (ou o lápis ao lado do seu tipo, ou o pequeno ícone de árvore em seu cartão na placa). O diálogo tem o **Tipo**, e abaixo dele o campo que se encaixa no tipo:

- **Épico** para uma história, funcionalidade, tarefa ou bug: o épico ao qual pertence, ou vazio para nenhum;
- **Ocorrência pai** para uma subtarefa: a história, funcionalidade, tarefa ou bug da qual é um passo;
- nada para um épico, que não tem pai.

Ambos os campos sugerem apenas ocorrências do mesmo projeto que se encaixam. Uma tarefa se torna uma subtarefa escolhendo *Subtarefa* e seu pai de uma só vez; uma subtarefa se torna uma tarefa escolhendo *Tarefa* (e um épico, se quiser). Abaixo dos campos, o diálogo diz o que mudará. Ambas as mudanças aparecem no histórico da ocorrência.

Alguns tipos não podem ser escolhidos; eles são mostrados em cinza com a razão:

- uma ocorrência com subtarefas (ou um épico com ocorrências) mantém seu nível enquanto tiver elas;
- uma execução de teste permanece uma execução de teste, um processo permanece um processo, e nenhuma outra ocorrência se torna uma; um passo de um processo permanece uma subtarefa do seu processo;
- um tipo cujo fluxo de trabalho não tem o estado atual da ocorrência.

Em um épico, **Adicionar ocorrência existente** coloca uma história, funcionalidade, tarefa ou bug do projeto no épico; se estiver em outro épico, o diálogo diz isso antes de mover. Alterar o tipo ou o pai exige a permissão *Editar ocorrências*.

## Comentários {#comments}

A aba **Comentários** mostra a discussão sobre uma ocorrência, começando com as mais antigas.

- **Adicionar um comentário**: digite na caixa no fundo e escolha **Adicionar comentário**, ou pressione
  **Ctrl+Enter** (**⌘+Enter** em um Mac). Você então automaticamente acompanha a ocorrência.
- **Editar ou excluir** seu próprio comentário com o menu **⋯** no comentário. Comentários editados são
  marcados *editados*. Administradores do projeto podem editar e excluir comentários de qualquer pessoa.

Comentários, assim como descrições, podem ser formatados com Markdown: veja a próxima seção.

Adicionar um comentário atualiza a data *Atualizado* da ocorrência, mas nunca interfere com alguém que está
editando a ocorrência no mesmo momento.

## Rastreamento de tempo {#time-tracking}

Abaixo de cada editor de comentários está o campo **Tempo despendido**: quanto tempo o trabalho levou. Digite-o em dias,
horas e minutos, em qualquer ordem, com ou sem espaços:

| Você digita | Isso significa |
|---|---|
| `15h`, `13m`, `1h 30m`, `2h30m` | horas e minutos |
| `1.5h`, `0,5d` | decimais para dias e horas |
| `4d` | 4 dias de 8 horas (o comprimento do dia é definido pelo administrador do BuggyWuggy) |
| `2` | um número simples é horas |
| `0` | nenhum tempo, intencionalmente |

O campo mostra o que leu enquanto você digita (*= 32h*), ou o que está errado com ele. Os tempos são armazenados
em minutos, no máximo 999 horas por comentário, e sempre mostrados em horas e minutos: um relógio com
*1h 30m* ao lado da data do comentário. Todos que podem ver o comentário veem seu tempo.

- **Alterar o tempo**: edite o comentário com o menu **⋯**. Você também pode adicionar um tempo a um
  comentário mais antigo. Cada alteração de tempo está no histórico da ocorrência.
- **Tempo obrigatório**: um projeto pode exigir um tempo com cada comentário. Nesse caso, o campo tem um
  asterisco vermelho, e **Adicionar comentário** permanece desativado até que seja preenchido (`0` está bem). Um tempo
  que é obrigatório pode ser definido como `0`, mas não pode ser removido.
- **Nenhuma taxa de custo ainda**: em um projeto que exige tempo, você só pode comentar uma vez que um gestor orçamental tenha definido sua taxa de custo. Até lá, o editor está desativado, e o **?** ao lado dele
  nomeia os gestores orçamentários do projeto.

Respostas por e-mail e comentários importados nunca precisam de tempo.

### Orçamentos e taxas de custo {#budgets-and-cost-rates}

Gestores orçamentais (por padrão, o papel *Administradores* do projeto, com a permissão *Gestor orçamental*) veem os custos de tempo. Ninguém mais vê taxas, custos ou orçamentos: nem na página da ocorrência, nos e-mails, através da API ou em webhooks.

- **Configuração do projeto → Orçamento**: o orçamento do projeto (vazio para nenhum orçamento), se o tempo é necessário, e a **taxa de custo** (uma quantidade por hora) de cada pessoa que pode comentar no projeto. Pessoas sem uma taxa aparecem primeiro.
- **Quem é um gestor orçamental**: membros do papel *Administradores* do projeto. Para dar a alguém esse direito, adicione-os a esse papel sob **Pessoas e papéis**; para removê-lo, remova-os. Dar esse direito sem administração do projeto ainda não é possível na interface web.
- **As taxas são congeladas ao fazer a reserva**: um tempo mantém a taxa do momento em que foi inserido, então uma nova taxa se aplica apenas ao tempo reservado a partir daí. Tempo reservado sem uma taxa não tem custo e é mostrado como *horas sem uma taxa de custo*. Uma vez que essas pessoas tenham uma taxa, **Aplicar taxas atuais onde necessário** (ao lado dessa linha na *Visão geral*) dá a esse tempo sua taxa atual e seu custo, após uma confirmação. Tempo que já tinha uma taxa mantém a mesma.
- **Tempo e orçamento** na coluna da direita de uma ocorrência: o tempo e custo da ocorrência (com suas subtarefas, se tiver) e o orçamento do projeto: usado e restante, com uma barra que fica laranja a partir de 90 % e vermelha acima do orçamento.
- **Mover uma ocorrência** para outro projeto deixa seu tempo e custo no orçamento do projeto onde o trabalho foi feito; o painel mostra como *gasto no projeto ABC*.

## Formatação de texto com Markdown {#formatting-text-with-markdown}

Descrições e comentários são escritos em **Markdown**, o formato usado por GitHub e GitLab. Texto
sem qualquer formatação simplesmente fica como você digitou: cada quebra de linha é mantida.

Enquanto você digita, uma **antevisão** ao lado do texto mostra o resultado; quando há pouco espaço,
mude entre **Escrever** e **Antevisão** acima do texto. A barra de ferramentas acima do texto adiciona a formatação para você, ao redor do texto selecionado ou no cursor: negrito, itálico, riscado,
código, link, listas, uma lista de tarefas, uma citação e um bloco de código. **Ctrl+B**, **Ctrl+I** e **Ctrl+K**
(**⌘** em um Mac) tornam a seleção negrito, itálico ou um link; **Ctrl+Z** desfaz a ação.

| Você digita | Você obtém |
|---|---|
| `**bold**`, `_italic_`, `~~struck~~` | **negrito**, *itálico*, riscado |
| `` `code` `` | `code`, para nomes, comandos e pequenos trechos de código |
| Uma linha com três crases, o código, e novamente três crases | Um bloco de código |
| `# Heading`, `## Smaller heading` | Títulos |
| `- item` ou `1. item` no início das linhas | Uma lista com marcadores ou numerada |
| `- [ ] to do` e `- [x] done` | Uma lista de tarefas com caixas de seleção |
| `> text` | Uma citação |
| `[text](https://example.org)` | Um link; um endereço `https://…` simples se torna um link por si só |
| `BUG-12` | Um link para a ocorrência BUG-12, quando o projeto BUG existe |
| `![screenshot](attachment:screen.png)` | A imagem `screen.png` dos anexos da ocorrência |
| Uma tabela com `\|` entre as colunas e uma linha `\|---\|---\|` abaixo do cabeçalho | Uma tabela |

**Imagens** são mostradas apenas dos próprios anexos da ocorrência: anexe a imagem primeiro, depois
escolha o botão de imagem na barra de ferramentas e selecione-a, ou digite `![description](attachment:file
name)`. Escreva um nome de arquivo com espaços como `<attachment:my screen.png>`. Uma imagem de outro
site é mostrada como um link, para que ler uma ocorrência nunca revele a outro servidor quem
você é. `[the log](attachment:server.log)` liga para um anexo que não é uma imagem.

HTML no texto é mostrado como texto, não como HTML. As notificações por e-mail mostram a mesma formatação;
imagens aparecem lá como links.

## Anexos {#attachments}

Anexe arquivos, como capturas de tela, logs ou documentos, na seção *Anexos* de uma ocorrência:

- Escolha **Anexar arquivos** e selecione um ou mais arquivos, ou
- arraste arquivos do seu computador e solte-os na seção *Anexos*.

Imagens (PNG, JPEG, GIF e WebP) são mostradas como miniaturas; clique em uma para vê-la maior. Outros
arquivos são listados com seu tamanho, quem os adicionou e quando; clique no nome para baixá-lo.
Por segurança, arquivos como páginas HTML ou desenhos SVG sempre são baixados, nunca abertos em
BuggyWuggy em si mesmo.

Existe um tamanho máximo por arquivo (50 MB a menos que seu administrador tenha alterado); a seção
mostra o limite enquanto estiver vazia.

Para excluir um anexo, escolha o ícone de lixeira ao lado dele, ou na pré-visualização de uma imagem.
Adicionar e excluir anexos é registrado no histórico da ocorrência. Anexos não podem ser
adicionados a ocorrências de projetos arquivados.

## Ligando ocorrências {#linking-issues}

Ligação mostra como as ocorrências se relacionam entre si, também entre projetos. As relações disponíveis são:

| Relação | Visto a partir da outra ocorrência |
|---|---|
| blocks | é bloqueado por |
| relates to | relaciona-se com |
| duplicates | é duplicado por |
| clones | é clonado por |

Para adicionar uma ligação, escolha **Link issue** na seção *Linked issues*:

1. Escolha a relação, como vista a partir desta ocorrência. Por exemplo: *esta ocorrência* **blocks** …
2. Em **Issue**, digite a chave da outra ocorrência ou algumas palavras do seu resumo, e selecione-a
   das sugestões.
3. Escolha **Link**.

A ligação aparece em ambas as ocorrências, formulada de cada lado (*blocks BUG-2* em uma, *é bloqueado por
BUG-1* na outra), e é registrada no histórico de ambas. Remova uma ligação com o **✕**
ao lado dela.

Você só vê links para ocorrências às quais você tem acesso.

## Acompanhando ocorrências {#watching-issues}

Escolha **Acompanhar** em uma ocorrência para acompanhá-la, e **Deixar de acompanhar** para parar. O número ao lado
do botão mostra quantas pessoas acompanham a ocorrência. Se você puder gerenciar visualizadores, passar o mouse sobre
o botão mostra seus nomes.

Você acompanha automaticamente as ocorrências que você cria, as ocorrências das quais você é o autor e as ocorrências nas quais você
comenta.

Os visualizadores recebem [notificações por e-mail](#e-mail-notifications) sobre alterações.

## Ocorrências com acesso restrito {#restricted-issues}

A maioria das ocorrências pode ser vista por todos os que podem ver o projeto. Uma **ocorrência com acesso restrito**, por exemplo, um problema de segurança ou uma questão sobre uma pessoa, só pode ser vista por:

- seu **atribuído** e os membros de seu **grupo responsável** (veja
  [Atribuir a um grupo](#assigning-to-a-group));
- seus **visualizadores**: pessoas e grupos escolhidos para essa ocorrência;
- pessoas com a permissão do projeto *Ver ocorrências com acesso restrito* (por padrão, os *Administradores* do projeto).

Para todos os outros, a ocorrência não existe: ela não aparece em buscas, filtros, contagens, na placa, *Minhas ocorrências* ou nas ligações e subtarefas de outras ocorrências, e um link direto responde *Não encontrado*. Seus comentários, anexos e histórico estão ocultos da mesma forma. E-mails sobre ela só vão para as pessoas que podem vê-la, e os webhooks enviam apenas sua chave e estado.

A coluna da direita da página da ocorrência mostra **Visibilidade**: *Todo mundo no projeto* ou **Restrito** com os visualizadores. **Alterar** abre um diálogo com um interruptor **Restrito** e os visualizadores, onde você adiciona pessoas e grupos ou os remove. Apenas os detentores de *Ver ocorrências com acesso restrito* podem alterar isso; para os outros, o botão está desativado com um **?**. Cada alteração aparece no histórico da ocorrência.

Coisas para saber:

- **O autor da ocorrência não é um visualizador por si só.** Adicione-os quando eles devem continuar acompanhando a ocorrência.
- Uma ocorrência com acesso restrito em uma lista mostra um **travessão** antes de seu resumo.
- Quando uma ocorrência **principal** está restrita e você não pode vê-la, a ocorrência mostra
  *uma ocorrência restrita* no seu lugar. Um épico ou ocorrência diz quantas de suas subtarefas restritas
  ela deixa de fora.
- O tempo gasto em uma ocorrência com acesso restrito ainda conta no orçamento do projeto e em *incluindo
  subtarefas* de sua principal, sem dizer aos gestores orçamentários qual é a ocorrência.
- Quando uma ocorrência com acesso restrito se move para outro projeto, a ocorrência fechada com a chave antiga que fica para trás está restrita para as mesmas pessoas.

## Testes {#tests}

Um **caso de teste** é um teste reutilizável: um nome, uma descrição e uma lista de passos. Cada passo tem uma **ação** (o que fazer) e, opcionalmente, um **resultado esperado**. Uma **execução de teste** é uma ocorrência do tipo **Teste** que executa um caso de teste: ela obtém sua própria cópia dos passos, e cada passo obtém um resultado.

### Escrevendo casos de teste {#writing-test-cases}

Abra um projeto e escolha a aba **Ensaios**. Ele lista os casos de teste com o número de passos
e execuções, e o resultado e data da última execução completa. Clique no nome para ler seus passos.

Pessoas com a permissão do projeto *Criador de testes* (por padrão, os *Administradores* do projeto)
usam **Novo caso de teste**, e o menu **⋯** de um caso de teste para **Editar**, **Copiar**, **Arquivar** e
**Excluir**. Para outros, essas opções estão desativadas com um **?**. **Copiar** pede o **projeto** da
cópia: este projeto ou outro onde você é um criador de testes. Em outro projeto, a cópia
mantém seu nome; no mesmo projeto, ela começa como *Cópia de …*. No editor:

- o nome deve ser único no projeto; a descrição, ações e resultados esperados são
  Markdown;
- **Adicionar um passo** adiciona um no final; as setas movem um passo para cima ou para baixo;
- *Resolver a execução automaticamente quando passar*: veja abaixo.

Alterar um caso de teste nunca altera execuções que já existem: uma execução concluída sempre mostra o que foi
realmente testado. Um caso de teste que tem execuções não pode ser excluído; **arquive-o** em vez disso. Um caso de teste arquivado
não pode mais ser escolhido para uma nova execução (ative *Mostrar casos de teste arquivados* para ver e
restaurá-lo).

### Executando um teste {#running-a-test}

Qualquer pessoa que possa criar ocorrências no projeto pode executar um teste: **Criar ocorrência**, tipo **Teste**, e
escolha o **Caso de teste**. O resumo se torna *Teste: <name>*, o qual você pode alterar. Quando o
projeto ainda não tem casos de teste, o tipo *Teste* está desativado na lista.

A página da ocorrência então mostra o painel **Passos de teste**: o caso de teste, uma barra de progresso
(*5 / 7 executado, 1 falhou*) e por passo a ação, o resultado esperado e os botões
**Passado**, **Falhou** e **Não executado**. Quando um passo falha, um campo **Nota** abre para o que deu
errado. Cada passo mostra quem definiu seu resultado e quando. Os passos podem ser feitos em qualquer ordem.

Os resultados podem ser definidos pela **atribuída a** da execução, seu **autor da ocorrência** e pessoas que podem **editar** a
ocorrência. Para outros, os botões estão desativados com um **?**.

Quando nenhum passo está *não executado* mais, a execução é **completa**: *Passado* quando todos os passos passaram,
caso contrário *Falhou*. Definir um passo de volta para *não executado* torna-o incompleto novamente. Concluir uma execução
não altera seu estado: resolva-a como qualquer outra ocorrência. Exceto quando o caso de teste tem
**Resolva a execução automaticamente quando passar**: uma execução que passa então é resolvida como *Concluída*,
desde que a pessoa que definiu o último resultado possa transitar a ocorrência. Uma execução que falha nunca é resolvida automaticamente.

Cada resultado e a conclusão aparecem no histórico da ocorrência, e os acompanhadores recebem-os em um único
*e-mail de atualização da ocorrência*. O tipo de uma execução não pode ser alterado, e nenhuma outra ocorrência pode se tornar uma execução.
Transferida para outro projeto, uma execução mantém seus passos e resultados.

### Encontrando execuções {#finding-runs}

Listas de ocorrências e a placa mostram o progresso de uma execução como **5/7**: vermelho quando um passo falhou, com um sinal de verificação ou uma cruz quando concluído. Na busca, **Mais** tem os filtros **Caso de teste** (escolha um projeto primeiro) e **Resultado do ensaio** (*Não concluído*, *Aprovado*, *Falhou*). O número de execuções na aba Testes vincula-se às execuções desse caso de teste.

## Processos {#processes}

Um **processo** é um trabalho que várias pessoas realizam em uma ordem fixa, como o onboarding de um novo colega: a TI cria a conta, depois a Finanças pede um laptop enquanto a RH realiza uma verificação de antecedentes, e quando ambos estão concluídos, o gestor tem uma reunião de boas-vindas. Uma **definição de processo** descreve os passos uma vez; toda vez que você **inicia** um processo, o BuggyWuggy cria uma ocorrência do tipo **Processo** com uma **subtarefa por passo**. Um passo se torna o trabalho de alguém somente quando os passos que ele **espera por** estão concluídos.

### Descrevendo um processo {#describing-a-process}

Abra um projeto e escolha a aba **Processos**. Ele lista as definições com o número de
passos, os processos ainda em execução e todas as execuções. Clique no nome para ver seu fluxo.

Pessoas com a permissão do projeto *Criador de processo* (por padrão, os *Administradores* do projeto) usam **Novo processo**, e o menu **⋯** para **Editar**, **Copiar**, **Arquivar** e **Excluir**. Para outros, essas opções estão desativadas com um **?**. No editor, por passo:

- **Resumo** e **Descrição** (Markdown): eles tornam-se a subtarefa do passo;
- **Quem faz:** *um usuário*, *um grupo* (o passo espera na fila do grupo
  [queue](#assigning-to-a-group)), *uma função do projeto*, *quem iniciar o processo*, ou *escolhido no início* (a pessoa que iniciar escolhe um usuário ou grupo). Uma **função do projeto** (como *Testadores*) faz uma definição funcionar em todos os projetos: quando o processo começa, o passo vai para o membro da função no projeto. Um membro é um usuário, ou um grupo como um todo (sua fila); apenas membros que podem ser atribuídos a ocorrências contam. Quando ninguém conta, o diálogo de início diz se a função está vazia no projeto, ou tem membros que não podem ser atribuídos a ocorrências (neste caso, dê à função *Usuário atribuível* no seu esquema de permissão, ou escolha alguém por si mesmo);
- **Espera por:** os passos que devem ser feitos primeiro. Um novo passo espera pelo anterior, então uma lista simples permanece simples; escolha vários passos para juntar passos paralelos, ou nenhum para um passo que começa imediatamente;
- **Duração** (opcional), em dias ou horas de tempo calendário: o prazo do passo, contado a partir de quando ele se torna a vez de alguém;
- **Caso de teste** (opcional): o passo é uma [execução de teste](#tests) desse caso de teste;
- **Oculto:** apenas a pessoa que iniciou o processo, quem fizer o passo e pessoas com
  *Visualizar ocorrências com acesso restrito* podem vê-lo (veja [Ocorrências com acesso restrito](#restricted-issues)).

O **Fluxo** ao lado dos passos mostra o resultado como uma árvore: cada passo recuado por quantos passos vêm antes dele, com uma seta para os passos que ele espera. O BuggyWuggy recusa uma definição sem um passo que começa imediatamente, e um **loop** (um passo que espera por si mesmo, também por meio de outros passos). *Resolver o processo automaticamente quando ele for concluído* resolve a ocorrência do processo como *Concluído* quando o último passo for concluído.

Alterar uma definição nunca altera processos que já estão em execução. Uma definição que já foi iniciada não pode ser excluída; **arquive-a** em vez disso.

### Iniciar um processo {#starting-a-process}

**Criar ocorrência**, tipo **Processo**, e escolha o **Processo**. Quando os passos são *escolhidos no início*, o diálogo pergunta quem faz cada um deles. Para um passo dado a uma **função do projeto**, o diálogo mostra o único membro da função ou permite que você escolha um dos seus membros quando houver vários; quando ninguém no projeto tem a função, você escolhe qualquer pessoa, com uma nota para preencher a função em *Configurações do projeto → Pessoas e funções*. Quando o projeto não tem processos, o tipo *Processo* está desativado. Você é o **iniciador** do processo.

Quem faz um passo é definido no início: alguém que entra em uma função depois não assume um passo em execução. O fluxo mostra a função, como em *Testadores: Piet Jansen*, até que o passo seja reatribuído.

Passos que não esperam por nada começam imediatamente; os outros estão **esperando**. Um passo em espera não tem ninguém atribuído ainda (o painel mostra quem está *planejado*), é excluído das listas de ocorrências, *Minhas ocorrências*, filas de grupos e a placa, e não pode ser movido pelo fluxo de trabalho: seus botões estão desativados com um **?** que nomeia os passos pelos quais ele está esperando. Você pode comentar sobre ele. Na busca, **Mais → Estado do passo do processo** encontra passos pelo estado, incluindo os que estão esperando.

Quando é a vez de um passo, seu usuário ou grupo é atribuído *pelo processo* e eles recebem o e-mail *Sua vez*. A página do passo diz *Parte do processo … — visualizar o fluxo*.

### Concluído, rejeitado, escalado {#done-rejected-escalated}

Um passo é **concluído** quando sua ocorrência é resolvida com uma resolução que **conta como concluída** (por padrão *Done* e *Fixed*; os administradores alteram isso em **Administração → Resoluções**). Os passos que esperam por ele então começam. Qualquer outra resolução, como *Won't Fix*, **rejeita** o passo. Um passo com um caso de teste é concluído quando seu teste passa; sua subtarefa então é resolvida como *Done*.

Um passo rejeitado, um teste falhado ou um prazo ultrapassado **escalado** o processo para seu iniciador: o processo e o passo mostram um banner vermelho, o passo é vermelho no fluxo, e o iniciador recebe o e-mail *Processo escalado*. Um passo atrasado permanece com seu responsável, que pode continuar.

O painel **Processo** na ocorrência do processo mostra o fluxo com o estado de cada passo, quem o faz, seu prazo e escalada. Passos ocultos que você pode não ver aparecem como *Passo 3: sem direitos de acesso*.

### Alterando um processo em execução {#changing-a-running-process}

Apenas o **iniciador** pode alterar um processo em execução, a partir do menu **⋯** de um passo ou dos botões
abaixo do fluxo (para outros, eles estão desativados com um **?**):

- **Abrir novamente** um passo escalado: a ocorrência de um passo rejeitado é aberta novamente;
- **Reatribuir** um passo a outro usuário ou grupo, também enquanto ele aguarda;
- **Pular** um passo, com uma razão: os passos que aguardam por ele prosseguem como se ele tivesse sido concluído, e sua
  ocorrência é fechada;
- **Alterar o prazo**, ou removê-lo; um prazo posterior encerra uma escalada atrasada;
- **Adicionar passo**, aguardando passos do processo, para um usuário, um grupo, uma função do projeto (resolvido
  imediatamente, como no início) ou o iniciador;
- **Parar o processo**: passos abertos e a ocorrência do processo são fechados com *Won't Fix*.

Quando o iniciador é desativado, os administradores do projeto assumem essas ações e as
mensagens de escalada. Quando todos os passos estão concluídos ou pulados, o processo é **concluído** e o
iniciador recebe o e-mail *Processo concluído*. Os passos e o processo não podem ser movidos para outro
projeto, alterar seu tipo ou sair do processo.

### Exportar e importar {#export-and-import}

Uma definição de processo pode ser escrita em um arquivo e lida novamente, para alterá-la em um editor de texto, mantê-la em controle de versão ou usá-la em outro projeto ou instalação. O arquivo é YAML e não contém IDs de registros: os passos se referem uns aos outros por sua **chave**, pessoas e grupos pelo nome de usuário e nome do grupo, casos de teste pelo nome.

Cada passo tem uma **chave**, mostrada ao lado do seu resumo no editor: letras minúsculas, dígitos e `-`, no máximo 50 caracteres, únicas dentro da definição. Deixe-a vazia e o BuggyWuggy cria uma a partir do resumo (*Prepare o laptop* se torna `prepare-the-laptop`; uma segunda `prepare-the-laptop-2`). A chave permanece quando o resumo muda, então uma importação sabe que um passo foi alterado em vez de substituído.

No menu **⋯** de uma definição:

- **Exportar como YAML** baixa `<name>.process.yaml` (pessoas com *Criador de processo* no projeto, também em um projeto arquivado);
- **Importar sobre isto...** substitui os passos, descrição e auto-resolução dessa definição com um arquivo; seu nome permanece;
- **Salvar como modelo** adiciona a definição à [biblioteca](#process-templates) (apenas administradores).

**Importar...** ao lado de **Novo processo** cria uma nova definição a partir de um arquivo. Na janela de importação, escolha um arquivo ou cole o YAML e clique em **Verificar**. Nada muda ainda: a janela lista cada problema com sua linha no arquivo, ou o que a importação faria: passos adicionados, removidos e alterados (com os campos que mudam) e quantos processos em execução existem; esses mantêm seus próprios passos. **Importar** (ou **Substituir**) só se torna disponível após uma verificação bem-sucedida.

Um arquivo de outra instalação frequentemente nomeia pessoas, grupos, funções ou casos de teste que não existem aqui, e então a importação é recusada. Marque **Perguntar sobre usuários, grupos e funções ausentes no início** para
transformar esses passos em *escolhidos no início* em vez disso; um caso de teste ausente é então omitido de seu passo. A verificação lista quais passos isso afeta.

O arquivo:

```yaml
format: buggywuggy-process
version: 1
name: New employee
description: |
  Everything that must be arranged before the first working day.
autoResolve: true
steps:
  - key: account
    summary: Create the accounts
    assignee: { group: Support }
    duration: 8h
  - key: laptop
    summary: Prepare the laptop
    assignee: { user: piet }
    duration: 2d
  - key: intro
    summary: Introduction meeting
    assignee: chosen-at-start
    after: [account, laptop]
  - key: check
    summary: Check the access
    description: Log in with the new account and open every system on the list.
    assignee: initiator
    test: Login of a new employee
    hidden: true
    after: [intro]
```

| Campo | |
|---|---|
| `format`, `version` | Sempre `buggywuggy-process` e `1`. |
| `name`, `description`, `autoResolve` | Como no editor. `name` é usado apenas para uma nova definição e não deve estar em uso ainda no projeto. |
| `steps` | 1 a 100 passos, na ordem do editor. |
| `key` | Opcional; feito a partir do resumo quando omitido. |
| `summary`, `description` | Obrigatório e opcional, em formato Markdown. |
| `assignee` | `{ user: <username> }`, `{ group: <group name> }`, `{ role: <role name> }`, `initiator` ou `chosen-at-start`. |
| `after` | As chaves dos passos para os quais ele espera; `[]` ou omitido: ele começa imediatamente. |
| `duration` | Opcional: `<n>h` ou `<n>d`; um dia é 24 horas de tempo no calendário. |
| `test` | Opcional: o nome de um caso de teste do projeto. |
| `hidden` | `true` para um passo oculto; padrão `false`. |

Um campo desconhecido (um erro de digitação como `afer`) é um problema, não ignorado. Por segurança, o BuggyWuggy recusa arquivos maiores que 1 MB, mais de um documento, âncoras e aliases YAML e tags como
`!!java…`.

### Modelos de processo {#process-templates}

**A partir do modelo...** ao lado de **Novo processo** abre a **biblioteca**: exemplos que vêm com
BuggyWuggy (*Novo funcionário*, *Funcionário saindo*, *Lançamento*, *Solicitação de mudança*, *Solicitação de compra*)
na língua do seu perfil, e os modelos que os administradores adicionaram. Escolher um abre
o diálogo de importação com o modelo, então você pode revisá-lo e alterá-lo antes da importação. Os
exemplos dão passos para *quem iniciar o processo*, para uma função do projeto (*Lançamento* e *Solicitação de mudança*: *Desenvolvedores*, *Testadores*, *Proprietários do processo*; *Solicitação de compra*: *Gestores orçamentários*) ou
deixá-los *escolhidos no início*, então eles funcionam em todos os projetos imediatamente: uma função que ninguém
ainda tem é solicitada no início. *Novo funcionário* e *Funcionário saindo* perguntam no início, pois esse
trabalho não se encaixa em nenhuma função padrão. Funções são encontradas pelo nome: quando sua instalação renomeou uma, a
verificação relata isso. Após a importação, a definição fica autônoma: alterar o modelo
mais tarde não altera isso.

Administradores gerenciam a biblioteca em **Administração → Modelos de processo**; veja o
[Guia de Instalação](installation.md#process-templates).

## Pesquisando por ocorrências {#searching-for-issues}

Abra **Ocorrências** na barra superior. A página mostra uma lista de ocorrências e, acima dela, as condições de pesquisa. Cada ocorrência mostra sua *urgência* do TaskWarrior (veja [urgência do TaskWarrior](taskwarrior.md)). Cada alteração é aplicada imediatamente.

| Condição | |
|---|---|
| **Texto** | Palavras para pesquisar no resumo, descrição e comentários. Cada palavra deve ocorrer; as palavras também correspondem ao início de uma palavra mais longa (`migr` encontra *migration*). Uma chave de ocorrência como `BUG-12` encontra essa ocorrência. |
| **Projeto, Tipo, Estado, Prioridade** | Escolha um ou mais valores. O filtro de estado inclui estados personalizados dos projetos selecionados, ou de todos os projetos que você pode navegar se nenhum for selecionado. Um estado personalizado é rotulado com a chave do projeto. |
| **Atribuída a** | **Usuário atual** (quem usa a pesquisa), **Sem atribuição**, ou pessoas nomeadas. |
| **Resolução** | **Não resolvida** (trabalho ainda aberto), **Resolvida**, ou qualquer uma. |
| **Legendas** | Uma ou mais legendas; as ocorrências com qualquer uma delas correspondem. |
| **Mais** | **Autor da ocorrência**, **Grupo responsável** (**Nos meus grupos**, **Nenhum grupo** ou um dos seus grupos), e intervalos de datas para **Criado** e **Atualizado**. |

Dentro de uma condição, os valores são alternativas (estado *Aberta* **ou** *Reaberta*). Condições diferentes devem todas corresponder (estado … **e** atribuída a …).

**Ordenar por** escolhe a ordem: relevância (quando pesquisando por texto), atualizado, criado, chave, prioridade, estado, data de vencimento ou urgência. O botão ao lado dele alterna entre ascendente e descendente.
**Condições claras** remove todas as condições.

As condições de pesquisa são parte do endereço da página, então você pode favoritar uma pesquisa ou enviar seu link para um colega. Eles verão a mesma pesquisa, limitada aos projetos aos quais têm acesso.

Você só encontrará ocorrências em projetos aos quais pode ver, e das [ocorrências restritas](#restricted-issues)
apenas aquelas que pode ver.

## A placa {#the-board}

Todo projeto tem uma **placa** kanban: abra-a com **Placa** na lista de projetos ou na página do projeto. A placa mostra as ocorrências não resolvidas do projeto e as ocorrências resolvidas nos últimos 14 dias (o administrador pode alterar esse número), em **colunas**. Cada coluna mostra as ocorrências com um ou mais estados, por exemplo *Para fazer* (Aberta, Reaberta), *Em andamento* e *Feito* (Resolvida, Fechada). O número ao lado do nome da coluna indica quantas ocorrências ela contém; passe o mouse sobre o nome para ver seus estados.

Uma carta mostra o tipo da ocorrência, a chave, o resumo, a prioridade, a pessoa atribuída, o épico e
[a urgência do TaskWarrior](taskwarrior.md). Clique em uma carta para abrir a ocorrência.

**Natação** divide a placa em faixas horizontais: **Nenhum**, ou uma faixa por **Atribuída a**, **Épico** ou **Prioridade**. O administrador define qual opção a placa começa com; a escolha que você faz acima da placa é lembrada no seu navegador, por projeto. Subtarefas estão na faixa do épico do seu principal, e um épico está em sua própria faixa. Com faixas de **Atribuída a**, cada fila de grupo com ocorrências pendentes tem sua própria faixa (*Suporte da fila*); uma ocorrência assumida está na faixa do membro que a assumiu.

**Arraste uma carta** para alterá-la:

- **Para outra coluna**: a ocorrência passa pela transição de fluxo de trabalho para um estado dessa
  coluna, como com os botões de transição na página da ocorrência. Quando várias transições levam à
  coluna, ou a coluna significa *feita*, o BuggyWuggy pergunta qual transição e qual resolução usar.
  Quando nenhuma transição leva até lá a partir do estado da ocorrência, a carta volta.
- **Para outra faixa**: o campo da faixa muda: a pessoa atribuída (para *Não atribuída* remove
  e o grupo responsável; para uma fila de grupo coloca a ocorrência nessa fila, sem atribuição), o épico (para *Sem épico* remove), ou a prioridade. Apenas ocorrências padrão podem se mover para outro épico; uma subtarefa segue seu principal.
- **Para cima ou para baixo**: a ordem das ocorrências na placa. A ordem é a mesma em cada faixa
  e coluna: uma ocorrência que você move para o topo de *Para fazer* permanece acima das outras quando se move.

Um arraste pode fazer as três coisas ao mesmo tempo. Cada mudança aparece no **Histórico** da ocorrência, como a mesma mudança feita na página da ocorrência; um novo lugar na ordem aparece como *Classificação: Classificada mais alto* ou *Classificada mais baixo*. Ninguém é notificado por e-mail de uma nova ordem.

Você também pode mover uma carta com o teclado: use a tecla Tab para selecioná-la, pressione Espaço, mova-a com as teclas de seta e pressione Espaço novamente (Esc cancela).

Você precisa das mesmas permissões para a mesma mudança na página da ocorrência: *transição* para
outra coluna, *atribuir* para outra pessoa atribuída, e *editar* para outro épico, prioridade ou lugar.
Sem nenhuma delas, a placa é somente leitura. Ocorrências com um estado que não está em nenhuma coluna não são mostradas; a placa então diz quais estados são esses.

Administradores de projeto definem as colunas da placa em
[Configurações do projeto → Placa](#project-settings).

### Statuses personalizados {#custom-statuses}

Em **Configuração do projeto → Placa**, escolha **Adicionar estado** para definir uma etapa como *Em revisão*
ou *Pronto para testes*. Escolha-o no campo **Statuses** de uma coluna e salve. Você pode colocá-lo
em sua própria coluna ou compartilhar uma coluna com outros status.

O primeiro status personalizado dá ao projeto sua própria cópia do esquema de fluxo de trabalho compartilhado. Os status personalizados são incompletos e pertencem apenas a este projeto. Eles aparecem nas configurações da placa, transições de ocorrências e no [filtro de busca de ocorrências](#searching-for-issues). A partir de um status Concluído, reabra a ocorrência antes de movê-la para um status personalizado.

Remover uma coluna deixa seus status no fluxo de trabalho. Se você remover um status personalizado que
ocorrências ainda usam, escolha um status incompleto restante mapeado para uma coluna; essas ocorrências são
reatribuídas e a mudança é registrada em seu histórico. Para restaurar a placa padrão, primeiro
remova os status personalizados e salve. O projeto mantém seu próprio esquema de fluxo de trabalho.

Quando uma ocorrência em um status personalizado [move para outro projeto](#moving-an-issue-to-another-project),
ela assume o status inicial do fluxo de trabalho do destino.

## Filtros salvos {#saved-filters}

Um **filtro** é uma pesquisa salva.

- **Salvar uma pesquisa**: defina as condições, escolha **Salvar filtro**, insira um nome, escolha
  quem pode usá-lo e escolha **Salvar**:
  - **Só eu**
  - **Todos os usuários conectados**
  - **Membros de um projeto**: todos os que podem ver o projeto escolhido.
- **Usar um filtro**: abra o menu **Filtros**. Ele lista *Meus filtros* e os filtros que outros
  compartilharam com você.
- **Alterar um filtro**: abra-o e altere as condições. O título mostra *Modificado*.
  - **Gravar alterações** armazena as novas condições no seu filtro.
  - **Eliminar as alterações** restaura as condições salvas.
  - **Gravar como...** armazena as condições como um novo filtro. Isso também funciona para filtros que alguém
    compartilhou com você.
- **Renomear, compartilhar ou excluir** seu próprio filtro com o menu **⋯** ao lado do seu título.

Um filtro com **Atribuída a: Usuário atual** mostra a cada pessoa suas próprias ocorrências. Um filtro compartilhado
como *Minhas ocorrências abertas* funciona então para todos.

## Exportando e imprimindo {#exporting-and-printing}

BuggyWuggy gera relatórios como **PDF** ou **ODT**. Um PDF é para impressão e envio; um ODT abre
no LibreOffice, Word e outros processadores de texto, então você pode alterá-lo antes de imprimi-lo.

| Relatório | Onde | O que contém |
|---|---|---|
| **Guião de teste** | *Testes* da aba de um projeto → **⋯** ao lado de um caso de teste → **Imprimir guião de teste** | Os passos com caixas vazias para marcar *Passado* ou *Falhou*, espaço para notas, e campos para testador, data, ambiente e assinatura. Para preencher no papel. |
| **Relatório de teste** | Uma execução de teste → **Exportar** | Os passos da execução com seus resultados, notas e quem os definiu quando. |
| **Visão geral dos testes** | Um projeto → **Relatórios** → **Visão geral dos testes** | Todas as execuções de teste, opcionalmente de uma versão de correção ou um processo: totais, o último resultado por caso de teste e cada execução. |
| **Lista de ocorrências** | **Ocorrências** → **Exportar** | As ocorrências da pesquisa atual, com as colunas que você escolher. |
| **Ocorrência** | Uma ocorrência → **Exportar** | Seus campos, descrição, subtarefas, ligações e comentários, e, se quiser, seu histórico. |
| **Relatório de tempo** | Um projeto → **Relatórios** → **Relatório de tempo** | Horas registradas em um período, por pessoa, por ocorrência e por dia ou semana. |
| **Notas de versão** | Um projeto → **Relatórios** → **Notas de versão** | As ocorrências de uma versão de correção, agrupadas por tipo. |

Cada exportação abre um diálogo com as opções do relatório e:

- **Formato**: PDF ou ODT.
- **PDF/A para arquivo**: um PDF que ainda será exibido da mesma forma em muitos anos; apenas para
  PDF.

Um relatório contém apenas o que você pode ver no BuggyWuggy:

- Ocorrências restritas que você não pode ver são excluídas de todos os relatórios.
- **Custos** no relatório de tempo são apenas para gestores orçamentários do projeto; para todos os outros
  a opção está desativada. As horas são visíveis para todos.
- **Notas de versão** excluem ocorrências restritas por padrão (*Apenas ocorrências que todos podem ver*), então
  você pode compartilhá-las com clientes.

Cada página tem o logotipo e o nome da organização no topo, e no fundo quem criou o
relatório quando, o número da página e que foi criado com o BuggyWuggy.

Imagens nas descrições e comentários são incluídas quando são anexos da ocorrência.
Listas de ocorrências e relatórios de tempo muito grandes são recusados; estreite a pesquisa ou o período. O
administrador define o nome da organização, logotipo e tamanho do papel; veja *Relatórios* na
[Guia de Instalação](installation.md#reports).

## Seu perfil {#your-profile}

Escolha **Perfil** no menu sob o seu nome para alterar:

- seu **nome completo** e **endereço de e-mail**;
- seu **idioma**: o idioma da interface web e dos e-mails que você recebe. Deixe-o
  vazio para seguir o idioma do seu navegador (os e-mails então usam o idioma padrão da
  instalação). A interface muda assim que você salva;
- seu **fuso horário** (armazenado para uso posterior; a interface web mostra horários no fuso
  horário do seu navegador);
- suas **notificações por e-mail**: veja abaixo;
- sua **senha**: insira a atual e a nova (pelo menos 12 caracteres) duas vezes.
  Você permanece conectado neste navegador; suas outras sessões são desconectadas.

Seu nome de usuário não pode ser alterado.

### Tokens de API {#api-tokens}

Scripts e outros programas podem usar o BuggyWuggy por meio de sua API com um **token de API pessoal**.
No seu perfil, sob **Tokens de API**, escolha **Novo token de API** e dê a ele:

- um **nome** que diga para que ele serve, por exemplo, "Script de backup";
- **Apenas para leitura**: o token pode visualizar coisas, mas não pode alterar nada (ativado por padrão);
- opcionalmente um **último dia**; sem um, o token funciona até você removê-lo.

O token (ele começa com `bw_`) é mostrado **uma vez**: copie-o imediatamente. O BuggyWuggy mantém apenas uma impressão digital dele, então não pode mostrá-lo novamente; se você perder, remova-o e crie um novo. O programa envia-o com cada solicitação como `Authorization: Bearer <token>`.

Um token funciona com **seus** direitos e não precisa de senha e nem de segundo fator, então mantenha-o tão seguro quanto uma senha. **Remova** um token que você não usa mais ou que possa ter vazado: ele para de funcionar imediatamente. A lista mostra quando cada token foi usado pela última vez. A conta de demonstração compartilhada não pode criar tokens.

## Notificações por e-mail {#e-mail-notifications}

O BuggyWuggy envia e-mails para você quando algo acontece com uma ocorrência que você **acompanha**, **relata** ou está **atribuída** a você: quando ela é criada, alterada, atribuída, move-se para outro estado, recebe um comentário ou um anexo, ou é excluída. Quando uma ocorrência é atribuída a alguém else, o anterior atribuído também recebe um e-mail. Enquanto uma ocorrência espera na fila de um [grupo](#assigning-to-a-group),
todos os membros do grupo recebem seus e-mails; uma vez que alguém a pegou, apenas o atribuído recebe. [Processos](#processes) enviam seus próprios e-mails: *É a sua vez* quando um passo se torna seu, e *Processo escalado* e *Processo concluído* para o iniciador. Eles são enviados imediatamente.

- **Um e-mail por cada surto de alterações.** Quando alguém faz várias alterações em uma ocorrência em um curto período de tempo, por exemplo, edita-a e depois comenta, você recebe um e-mail com todas elas, cerca de um minuto após a última alteração.
- **Não sobre suas próprias alterações**, a menos que você ative *Também sobre minhas próprias alterações* no seu
  perfil.
- **Apenas o que você pode ver.** Se você perder o acesso a um projeto, você não recebe mais e-mails sobre suas ocorrências.
- **Desativando e-mails:** no seu [perfil](#your-profile), desative *Me envie e-mails sobre ocorrências*.
  Cada e-mail tem um link para o seu perfil. Para parar de receber e-mails sobre uma única ocorrência, escolha **Parar de acompanhar** nessa ocorrência.

Os e-mails estão na língua do seu perfil. Os administradores podem alterar o texto dos e-mails;
veja o [Guia de Instalação](installation.md#mail-templates).

## Configurações do projeto {#project-settings}

Administradores do projeto (por padrão, a função *Administradores* do projeto) veem um botão **Configurações do projeto** na página do projeto. As configurações têm seis abas; a aba **Orçamento** é descrita em [Orçamentos e taxas de custo](#budgets-and-cost-rates).

**Detalhes**: nome, descrição, responsável pelo projeto e **atribuição padrão** (quem novas ocorrências são atribuídas quando o autor da ocorrência escolhe ninguém: ninguém, ou o responsável pelo projeto). Administradores do BuggyWuggy também podem alterar a **chave do projeto** aqui (as antigas chaves de ocorrência continuam funcionando), e **arquivar**, **restaurar** ou **excluir** o projeto:

- Um projeto arquivado é ocultado da lista de projetos (administradores podem mostrá-lo com *Mostrar projetos arquivados*) e é somente leitura: suas ocorrências podem ser visualizadas, mas não alteradas ou comentadas.
- Excluir um projeto exclui todas as suas ocorrências, comentários, anexos e histórico. Para confirmar, você deve digitar a chave do projeto.

**Componentes**: partes do produto, como *Backend* ou *Documentação*. Um componente pode ter um responsável e sua própria atribuição padrão: o padrão do projeto, o responsável pelo componente, o responsável pelo projeto, ou ninguém. Excluir um componente remove-o de todas as ocorrências.

**Versões**: lançamentos do produto. Use as setas para alterar a ordem; essa ordem é usada sempre que as versões são oferecidas. Com o menu **⋯** você pode editar uma versão, marcar como lançada, arquivá-la ou excluí-la (o que a remove de todas as ocorrências).

**Pessoas e papéis**: quem tem quais papéis neste projeto. Adicione grupos (por exemplo `users`) ou pessoas individuais a um papel, como *Usuários*, *Desenvolvedores*, *Administradores* ou *Gestores orçamentais*. Cada carta diz o que o papel pode fazer neste projeto. Papéis que ninguém tem no projeto ainda estão ocultos sob **Mais papéis**. As alterações são aplicadas imediatamente.

Para tornar alguém um gestor orçamental sem dar-lhe o restante das configurações: abra **Mais papéis**, e na carta *Gestores orçamentais* escolha-os sob *Adicionar usuário…*. *Testadores*, *Auditorias* e *Donos do processo* funcionam da mesma forma para casos de teste, ocorrências com acesso restrito e processos.

**Verificar uma pessoa**, no final da aba, responde *por que ela não pode…?*: escolha uma pessoa e veja todas as permissões que ela tem no projeto e de onde vêm (*papel Desenvolvedores, como membro do grupo suporte*), ou quais papéis dariam uma permissão que ela não tem.

Administradores do BuggyWuggy também escolhem o **esquema de permissão** do projeto aqui; veja [Esquemas de permissão](#permission-schemes).

**Placa**: as colunas da [placa](#the-board) do projeto. Um projeto começa com a placa padrão do administrador do BuggyWuggy. Dê a cada coluna um nome e os estados que ela mostra, e use as setas para alterar a ordem; um estado pode estar em apenas uma coluna, e estados que estão em nenhuma coluna são listados abaixo das colunas, pois suas ocorrências não são mostradas. Também escolha as natações com as quais a placa começa e quantos dias as ocorrências resolvidas ficam nela (0: elas saem da placa imediatamente). **Salvar** dá ao projeto essas colunas como suas próprias: alterações na placa padrão não se aplicam mais a ela. **Usar a placa padrão** desfaz isso.

## Permissões: por que não posso…? {#permissions-why-cant-i}

O que você pode fazer depende do seu papel em cada projeto. A maioria dos botões para coisas que você não pode fazer não são mostrados; alguns, como **Mover**, são mostrados em cinza com um **?** que explica o motivo. Com as configurações padrão:

| Você quer… | Quem pode |
|---|---|
| Ver um projeto e suas ocorrências, criar ocorrências, comentar, anexar arquivos, excluir seus próprios anexos | Todos no papel *Usuários* do projeto (por padrão todos os usuários) |
| Editar, atribuir, transitar e ligar ocorrências; ser atribuído a ocorrências; gerenciar visualizadores | *Desenvolvedores* e *Administradores* do projeto |
| Pegar uma ocorrência da fila de um grupo | Membros desse grupo que podem ser atribuídos a ocorrências no projeto |
| Ver todas as ocorrências restritas; restringir ocorrências e escolher seus visualizadores | *Administradores* e *Auditors* do projeto (permissão *Ver ocorrências restritas*) |
| Criar, alterar, arquivar e excluir casos de teste | *Administradores* e *Testadores* do projeto (permissão *Criador de testes*) |
| Executar um teste | Todos que podem criar ocorrências no projeto |
| Registrar resultados de testes | O responsável pela execução e o autor da ocorrência, e aqueles que podem editar ocorrências |
| Criar, alterar, arquivar e excluir definições de processo | *Administradores* e *Proprietários de processo* do projeto (permissão *Criador de processo*) |
| Iniciar um processo | Todos que podem criar ocorrências no projeto |
| Reabrir, reatribuir, pular ou adicionar passos, alterar prazos, parar um processo | Seu iniciador (os administradores do projeto quando o iniciador estiver desativado) |
| Excluir ocorrências; mover ocorrências para outro projeto (onde você pode criar ocorrências); editar ou excluir comentários e anexos de outras pessoas; alterar as configurações do projeto | *Administradores* do projeto |
| Ver e definir orçamentos, taxas de custo e *Tempo necessário*; corrigir o tempo de qualquer comentário | *Administradores* e *Gestores orçamentários* do projeto (permissão *Gestor orçamental*) |
| Criar projetos; arquivar, excluir ou redefinir projetos; gerenciar usuários, grupos, funções do projeto e esquemas de permissão | Administradores do BuggyWuggy |

Se você precisa fazer mais em um projeto, peça a um administrador do projeto para adicioná-lo ao papel que dá essa permissão; o **?** ao lado de um botão em cinza nomeia esses papéis. Um administrador do projeto pode ver exatamente o que você pode fazer com **Verificar uma pessoa** em *Configurações do projeto → Pessoas e papéis*.

Um projeto ou ocorrência para o qual você não tem acesso parece exatamente como uma que não existe (*Não encontrado*). Isso é intencional: não revela o que existe.

### Esquemas de permissão {#permission-schemes}

A tabela acima descreve as configurações padrão. O que você pode fazer em um projeto é decidido em três etapas:

1. **O projeto usa um esquema de permissão.** Cada projeto tem exatamente um; novos projetos recebem o esquema padrão. Um administrador do BuggyWuggy escolhe-o.
2. **O esquema dá a cada permissão aos titulares**, normalmente funções: *Gestor orçamental* vai para a função *Gestores orçamentais*. O esquema é o mesmo para cada projeto que o usa.
3. **O projeto coloca pessoas em funções.** Um administrador do projeto adiciona pessoas ou grupos às funções do seu projeto em *Configurações do projeto → Pessoas e funções*.

Assim, um esquema está ligado a projetos, nunca a uma pessoa ou grupo diretamente: alguém que é um gestor orçamental em um projeto não é um em outro, a menos que tenha essa função lá também. Um esquema pode dar uma permissão diretamente a um grupo ou a um usuário, mas isso então vale para **cada** projeto com esse esquema; funções são o método usual.

As **permissões globais** são separadas: *Administrar o BuggyWuggy*, *Criar projetos* e *Navegar por usuários* vão para grupos sob **Administração → Permissões globais**, e valem para todo o BuggyWuggy, não por projeto.

Os administradores do BuggyWuggy gerenciam os esquemas e funções:

- **Administração → Esquemas de permissão** lista os esquemas e os projetos que os usam.
  Abra um para ver uma tabela de todas as permissões do projeto contra as funções; marque uma caixa para conceder uma permissão, desmarque-a para removê-la. A mudança se aplica imediatamente a cada projeto que usa o esquema. Além das funções, uma permissão pode ir para o *responsável pelo projeto*, para *qualquer pessoa logada*, ou (com **Mostrar coluna**) para um grupo ou um único usuário.
- **Novo esquema** começa vazio; **Copiar** começa com um existente, para projetos que precisam de outras regras. Escolha o esquema do projeto em *Configurações do projeto → Pessoas e funções*.
  **Tornar padrão** dá esse esquema a novos projetos. Um esquema não pode ser excluído enquanto for o padrão ou projetos o usarem.
- Pelo menos um titular de *Administrar projeto* deve permanecer em cada esquema; o BuggyWuggy recusa uma mudança que bloquearia todos. Administradores do BuggyWuggy podem sempre alterar as configurações de cada projeto.
- **Administração → Funções do projeto** lista as funções, que existem em cada projeto: criar, renomear, descrever e excluir. Excluir uma função remove seus membros em cada projeto e suas permissões em cada esquema. *Administradores* não podem ser renomeados ou excluídos, pois novos projetos os dão ao seu líder. Uma função que definições de processo dão passos não pode ser excluída; a mensagem nomeia essas definições.
- Cada esquema e função mostra quem o alterou pela última vez e quando.

## Enviar feedback aos desenvolvedores {#sending-feedback-to-the-developers}

**Ajuda → Enviar feedback** envia um elogio, um relato de bug ou uma solicitação de recurso diretamente aos
desenvolvedores do BuggyWuggy (feedback@buggywuggy.org). Isso é um agradecimento às organizações que
apoiam o BuggyWuggy com uma doação anual: enquanto sua instalação tem um código de doação válido,
cada usuário pode enviar feedback. Sem um, o formulário é exibido, mas desativado, com a razão.
Bugs e desejos podem sempre ser relatados publicamente no repositório de código-fonte (veja
**Ajuda → Sobre o BuggyWuggy**).

Escolha o tipo de feedback, escreva um assunto e uma mensagem (com
[Markdown](#formatting-text-with-markdown)), e escolha **Enviar feedback**. O e-mail contém
seu nome, nome de usuário e endereço de e-mail, para que os desenvolvedores possam responder diretamente, o
endereço e a versão deste BuggyWuggy, e a doação da sua organização.

Os desenvolvedores não podem prometer agir em um dia, mas o feedback dos doadores vai para o topo de
sua lista de tarefas. Quando este BuggyWuggy ainda não pode enviar e-mail, a página mostra o e-mail, para enviá-lo
com seu próprio programa de e-mail.

## Suporte e formação {#support-and-training}

**Ajuda → Suporte e formação** pede ao Coderial BV, a parte comercial por trás do BuggyWuggy, serviços pagos (instalação, atualização, migração, configuração do BuggyWuggy) ou formação (para usuários ou administradores, online ou presencial). Está aberta a todos os usuários, independentemente de sua organização doar ou não: doações e serviços pagos são separados.

Escolha *Solicitação de serviço* ou *Solicitação de formação*, escreva um assunto e uma mensagem (com [Markdown](#formatting-text-with-markdown)); organização e telefone são opcionais. O e-mail vai para sales@coderial.com com seu nome, nome de usuário e endereço de e-mail, para que o Coderial possa responder diretamente, e o endereço e a versão deste BuggyWuggy. Quando este BuggyWuggy ainda não pode enviar e-mail, a página mostra o e-mail, para que você o envie com seu próprio programa de e-mail.

## Não disponível ainda {#not-available-yet}

Essas funcionalidades estão planejadas, mas não estão disponíveis na versão atual:

- Quadros Scrum com sprints e backlog, dashboards e relatórios
- Uma linguagem de consulta de texto como a JQL do Jira
