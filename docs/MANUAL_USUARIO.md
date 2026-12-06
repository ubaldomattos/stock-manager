# Manual do Usuário: Stock Manager

## 1. Apresentação da interface

O menu lateral tem cinco áreas:

| Menu | Para que serve |
|---|---|
| **Dashboard** | Resumo do estoque: indicadores, alertas de estoque baixo e movimentações recentes. |
| **Produtos** | Cadastro, consulta, edição, inativação e exclusão de produtos, além de entradas e saídas rápidas. |
| **Categorias** | Cadastro das categorias que agrupam os produtos. |
| **Movimentações** | Registro de entradas e saídas, histórico com filtros e estornos. |
| **Relatórios** | Resumo por período, estoque por categoria e exportação em CSV. |

Na barra superior ficam o nome da tela atual e o botão de **lua/sol**, que alterna entre
tema claro e escuro. Em telas pequenas (celulares), o menu fica recolhido no botão ☰ no canto
superior esquerdo, e as tabelas viram cartões, um por registro.

As etiquetas têm cores fixas em todas as telas:

| Etiqueta | Cor | Significado |
|---|---|---|
| **Entrada** | Verde | Movimentação que aumentou o saldo. |
| **Saída** | Vermelho | Movimentação que reduziu o saldo. |
| **Baixo** | Laranja | Saldo igual ou inferior ao estoque mínimo. |
| **Ativo** | Azul | Produto em uso, que aceita movimentações. |
| **Inativo** | Cinza | Produto fora de uso: não aceita movimentações e fica fora dos indicadores. |
| **Estornada** | Cinza | Movimentação já compensada por um estorno. |

![Tela inicial (Dashboard) no tema claro](imagens/dashboard-claro.png)

Mensagens de sucesso e de erro aparecem no canto inferior direito e somem sozinhas após
alguns segundos. Clique em uma mensagem para fechá-la antes.

## 2. Primeiros passos

1. Abra **Categorias** e clique em **Nova categoria**. Exemplos: "Papelaria", "Limpeza".
2. Abra **Produtos** e clique em **Novo produto**. Sem categorias cadastradas, o sistema avisa e leva você à tela de categorias.
3. Registre as entradas e saídas em **Movimentações** ou pelos botões de cada produto.

## 3. Categorias

- **Cadastrar:** clique em **Nova categoria**, informe o nome (até 100 caracteres) e clique em **Cadastrar**.
- **Editar:** clique em **Editar** na linha da categoria.
- **Excluir:** clique em **Excluir** e confirme. Categorias com produtos associados não podem ser excluídas.

O sistema não aceita duas categorias com o mesmo nome, mesmo com maiúsculas diferentes:
"Papelaria" e "PAPELARIA" são consideradas iguais.

## 4. Produtos

### 4.1 Cadastro

Clique em **Novo produto** e preencha:

| Campo | Regras |
|---|---|
| **Nome** | Obrigatório, até 150 caracteres. |
| **SKU** | Código único do produto (*Stock Keeping Unit*), definido pela empresa. Obrigatório, até 50 caracteres: letras, números, ponto, hífen, barra ou sublinhado, sem espaços. É salvo em maiúsculas. Ex.: `CAN-BIC-AZ`. |
| **Categoria** | Obrigatória. |
| **Descrição** | Opcional, até 500 caracteres. |
| **Quantidade inicial** | Saldo com que o produto começa. Se for maior que zero, é registrada no histórico como uma entrada "Saldo inicial". |
| **Estoque mínimo** | Quando o saldo ficar igual ou abaixo deste valor, o produto entra nos alertas. |
| **Preço de custo** e **Preço de venda** | Em reais, com até 2 casas decimais. O custo é usado no valor do estoque. |

Se a quantidade inicial for maior que zero, o sistema pede confirmação antes de cadastrar.

### 4.2 Consulta e filtros

A lista mostra nome, SKU, categoria, saldo, mínimo, preços e situação. Use os filtros no
topo, que se combinam entre si:

- **Buscar:** parte do nome ou do SKU, sem diferenciar maiúsculas. A lista é filtrada enquanto você digita.
- **Categoria** e **Situação** (ativos ou inativos).
- **Só estoque baixo:** mostra apenas os produtos em alerta.

![Lista de produtos com filtros, etiqueta "Baixo" e produto inativo](imagens/produtos.png)

### 4.3 Edição

Clique em **Editar**. Todos os dados podem ser alterados, **exceto o saldo**, que aparece
bloqueado. O saldo só muda por entradas e saídas, o que mantém o histórico completo.

### 4.4 Inativação e exclusão

- **Inativar:** use para produtos que saíram de linha. O produto deixa de aceitar movimentações e sai do dashboard, dos alertas e do valor do estoque. O histórico é preservado, e o produto pode ser **reativado** quando quiser.
- **Excluir:** só é possível para produtos **sem nenhuma movimentação**, inclusive o saldo inicial. Se o produto tiver histórico, o sistema mostra: *"Não é possível excluir o produto '...': ele possui movimentações de estoque. Inative-o em vez de excluí-lo."*

As duas ações pedem confirmação.

## 5. Entradas e saídas

Você pode registrar uma movimentação de dois jeitos:

- em **Movimentações**, pelos botões **Registrar entrada** e **Registrar saída**;
- em **Produtos**, pelos botões **Entrada** e **Saída** da linha do produto, que já vem selecionado.

### 5.1 Passo a passo

1. Escolha o **produto**. A lista mostra o saldo atual de cada um.
2. Informe a **quantidade**, um número inteiro maior que zero.
3. Confira a **data da movimentação**. Ela vem preenchida com hoje, pode ser retroativa, mas não futura.
4. Opcionalmente, escreva uma **observação** (entrada) ou **motivo** (saída). Exemplos: "Compra NF 1234", "Venda balcão", "Perda por avaria".
5. Clique em **Continuar**. O sistema mostra a confirmação com o saldo antes e depois, por exemplo **Saldo: 10 → 7**.
6. Clique em **Registrar entrada** ou **Registrar saída**.

Ao final, o sistema informa o novo saldo. Se o produto ficar com estoque baixo, aparece também
um aviso laranja.

### 5.2 Regras importantes

- **O estoque nunca fica negativo.** Uma saída maior que o saldo é recusada já no formulário. Se outra pessoa movimentar o mesmo produto ao mesmo tempo, o servidor confere de novo e responde: *"Saldo insuficiente para '...': disponível X, solicitado Y."*
- Produtos inativos não aparecem na lista de produtos para movimentar.
- A data informada é a data do fato (por exemplo, o dia do recebimento). O sistema também grava, à parte, a data e hora reais em que o registro foi feito.

## 6. Histórico de movimentações

A tela **Movimentações** lista todas as entradas e saídas, das mais recentes para as mais
antigas, 20 por página. Cada linha mostra:

| Coluna | Conteúdo |
|---|---|
| **Data** | Data informada na movimentação. |
| **Produto** | Nome e SKU. |
| **Tipo** | Entrada ou Saída, e a etiqueta "Estornada", se for o caso. |
| **Qtd.** | Quantidade movimentada. |
| **Saldo após** | Saldo do produto logo depois desta movimentação. |
| **Observação** | Texto informado. Estornos mostram "Estorno da movimentação #N". |
| **Registrado em** | Número da movimentação (#) e data e hora reais do registro. |

![Histórico de movimentações com uma entrada estornada](imagens/movimentacoes.png)

Filtros disponíveis: **produto**, **categoria**, **tipo** e **período** (De/Até, inclusive).
O botão **Limpar filtros** volta à lista completa.

Movimentações **não podem ser editadas nem excluídas**. Isso garante que o histórico seja
confiável. Para corrigir um lançamento errado, use o estorno.

## 7. Estorno (correção de lançamentos)

O estorno registra uma movimentação **oposta** com a mesma quantidade: o estorno de uma
entrada é uma saída, e o de uma saída é uma entrada. A movimentação original continua no
histórico.

1. Em **Movimentações**, localize a linha e clique em **Estornar**.
2. Leia a confirmação, que informa o que será registrado.
3. Opcionalmente, informe o **motivo**, como "Lançado em duplicidade".
4. Clique em **Estornar**.

Resultado:

- uma nova linha aparece com a observação "Estorno da movimentação #N - motivo";
- a original recebe a etiqueta **Estornada**;
- o saldo volta ao valor de antes do lançamento errado.

Regras:

- Cada movimentação pode ser estornada **uma única vez**. Depois do estorno, o botão some.
- Um estorno **não pode ser estornado**. Se o próprio estorno estiver errado, registre uma nova entrada ou saída.
- Estornar uma entrada exige saldo suficiente. Se as unidades já saíram, o sistema recusa com a mensagem de saldo insuficiente.
- Produtos inativos não podem ser estornados. Reative o produto antes.

**Exemplo:** você lançou por engano uma entrada de 5 unidades (saldo 10 → 15). Ao estornar,
o sistema registra uma saída de 5 (saldo 15 → 10), e o histórico mostra as duas linhas.

## 8. Alertas de estoque mínimo

Um produto entra em alerta quando está **ativo** e seu saldo é **igual ou inferior** ao estoque mínimo.

| Saldo | Mínimo | Alerta? |
|---|---|---|
| 2 | 5 | Sim |
| 5 | 5 | Sim (igual ao mínimo) |
| 6 | 5 | Não |
| 0 | 0 | Sim |

Onde os alertas aparecem:

- no **Dashboard**, no card "Estoque baixo", que fica laranja, e na tabela dos 10 mais críticos;
- em **Produtos**, com a etiqueta **Baixo** no saldo e o filtro **Só estoque baixo**;
- no aviso exibido logo após uma saída que deixa o produto em alerta.

Os mais críticos aparecem primeiro: os que estão mais abaixo do mínimo.

## 9. Dashboard

| Indicador | Como é calculado |
|---|---|
| **Produtos ativos** | Quantidade de produtos com situação Ativo. |
| **Categorias** | Quantidade de categorias cadastradas. |
| **Valor do estoque (custo)** | Soma de *saldo × preço de custo* de todos os produtos ativos. |
| **Estoque baixo** | Quantidade de produtos ativos em alerta. |

Abaixo dos indicadores ficam os **produtos com estoque baixo** (até 10, com o link
"Ver todos") e as **10 movimentações mais recentes**, pela ordem em que foram registradas.

## 10. Relatórios

### 10.1 Resumo de movimentações

Mostra, para cada produto que teve movimentação no período: total de **entradas**, total de
**saídas**, **variação** (entradas menos saídas), número de movimentações e **saldo atual**.

O período vem preenchido do dia 1º do mês até hoje. Ajuste os filtros de produto, categoria e
período e clique em **Gerar**. A última linha traz os totais.

Use para responder perguntas como "quanto saiu de cada produto neste mês?".

![Relatórios: resumo de movimentações e estoque por categoria](imagens/relatorios.png)

### 10.2 Estoque por categoria

Mostra, para cada categoria: quantidade de produtos ativos, total de unidades e valor a custo.
Categorias sem produtos também aparecem, com zero. A última linha traz os totais.

### 10.3 Exportação em CSV

Há duas exportações. Escolha os filtros e clique no botão de download. O arquivo é baixado na hora.

| | **Produtos** | **Movimentações** |
|---|---|---|
| Filtros | Categoria, situação, só estoque baixo | Produto, categoria, tipo, período |
| Conteúdo | Dados cadastrais, saldo, mínimo, preços, valor em estoque, situação e alerta | Data, data e hora do registro, tipo, produto, categoria, quantidade, saldo após, observação e estorno |
| Ordem | Nome do produto | Cronológica (como um extrato) |
| Nome do arquivo | `produtos-AAAA-MM-DD.csv` | `movimentacoes-AAAA-MM-DD.csv` |

O botão **Exportar CSV** nas telas de Produtos e Movimentações exporta exatamente o que está
filtrado na tela.

Exemplo de CSV de movimentações:

```csv
ID;Data;Registrado em;Tipo;SKU;Produto;Categoria;Quantidade;Saldo após;Observação;Estorno de
1;06/12/2026;06/12/2026 10:15:02;Entrada;CAN-1;Caneta azul;Papelaria;10;10;Saldo inicial;
2;06/12/2026;06/12/2026 10:20:41;Saída;CAN-1;Caneta azul;Papelaria;3;7;Venda balcão;
3;06/12/2026;06/12/2026 10:22:10;Entrada;CAN-1;Caneta azul;Papelaria;3;10;Estorno da movimentação #2;2
```

### 10.4 Abrindo no Excel

Dê dois cliques no arquivo. Ele já está no formato do Excel em português: acentos corretos,
colunas separadas por `;`, valores como `1234,50` (reconhecidos como número) e datas `dd/mm/aaaa`. Se as colunas
aparecerem juntas, use **Dados → De Texto/CSV**, com origem **UTF-8** e delimitador
**Ponto e vírgula**.

Textos que começam com `=`, `+`, `-` ou `@` aparecem com um apóstrofo na frente (ex.: `'=1+1`).
Isso é proposital: impede que a planilha execute o texto como fórmula.

## 11. Alternância entre tema claro e escuro

Clique no ícone de **lua** (para o tema escuro) ou de **sol** (para o tema claro), na barra
superior. A escolha fica salva no navegador e vale nas próximas visitas. No primeiro acesso,
o sistema segue a preferência do sistema operacional.

![Dashboard no tema escuro](imagens/dashboard-escuro.png)

No celular, o menu fica no botão ☰ e cada linha das tabelas vira um cartão:

<img src="imagens/mobile.png" alt="Lista de produtos no celular" width="320">

## 12. Mensagens frequentes

| Mensagem | O que significa | O que fazer |
|---|---|---|
| "Já existe uma categoria com o nome '...'." | Nome repetido | Use outro nome ou edite a categoria existente. |
| "Não é possível excluir a categoria '...': ela possui N produto(s) associado(s)." | Há produtos na categoria | Mova os produtos para outra categoria antes. |
| "Já existe um produto com o SKU '...'." | SKU repetido | Use outro código. |
| "Saldo insuficiente para '...': disponível X, solicitado Y." | Saída maior que o saldo | Reduza a quantidade ou registre uma entrada antes. |
| "O produto '...' está inativo e não pode receber movimentações." | Produto inativo | Reative o produto em **Produtos**. |
| "Esta movimentação já foi estornada." | Estorno repetido | Nada a fazer: o estorno já existe no histórico. |
| "A data inicial não pode ser posterior à data final." | Período invertido | Corrija as datas De/Até. |
| "O registro foi alterado por outra operação. Atualize a página e tente novamente." | Outra pessoa editou o mesmo produto ao mesmo tempo | Recarregue a página e refaça a edição. |
| "Não foi possível conectar ao servidor." | A aplicação não está em execução | Inicie a aplicação (veja o Manual de Instalação). |
