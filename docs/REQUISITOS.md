# Documento de Requisitos: Stock Manager

## 1. Objetivo do sistema

Permitir que uma pequena empresa controle o estoque dos seus produtos: cadastro de produtos e
categorias, registro de **entradas** e **saídas**, histórico completo e rastreável das
movimentações, alertas de **estoque mínimo**, dashboard e relatórios com exportação em CSV.

O sistema garante que o saldo de cada produto nunca fique negativo e que todo saldo tenha
origem no histórico. Cada alteração de saldo e o registro da movimentação correspondente
acontecem na mesma transação, inclusive com operações simultâneas.

## 2. Escopo

**Dentro do escopo**

- Cadastro, consulta, edição e exclusão de categorias e produtos.
- Inativação e reativação de produtos.
- Registro de entradas, saídas e estornos (movimentações compensatórias).
- Histórico de movimentações com filtros por produto, categoria, tipo e período.
- Alertas e listagem de produtos com estoque baixo.
- Dashboard com indicadores e movimentações recentes.
- Relatórios de movimentação por período e de estoque por categoria.
- Exportação de produtos e movimentações em CSV.
- Interface web responsiva com tema claro e escuro.

**Fora do escopo (nesta versão)**

- Autenticação e controle de acesso. A aplicação se destina a uso local.
- Múltiplos depósitos ou localizações de estoque.
- Pedidos de compra e venda, notas fiscais e integração com sistemas externos.
- Edição ou exclusão de movimentações. Correções são feitas por estorno.
- Custo médio ponderado. O valor do estoque usa o preço de custo atual do produto.

## 3. Requisitos funcionais

| ID | Requisito |
|---|---|
| RF01 | O sistema deve permitir cadastrar, consultar, editar e excluir categorias. |
| RF02 | O sistema não deve permitir categorias com nomes repetidos, sem diferenciar maiúsculas de minúsculas. |
| RF03 | O sistema deve impedir a exclusão de categorias que tenham produtos associados. |
| RF04 | O sistema deve permitir cadastrar, consultar, editar e excluir produtos com nome, SKU, descrição, categoria, quantidade, estoque mínimo, preço de custo, preço de venda, situação e datas de criação e de última atualização. |
| RF05 | O SKU deve ser único, sem diferenciar maiúsculas de minúsculas. |
| RF06 | A quantidade de um produto só pode ser informada no cadastro (saldo inicial). Depois disso, só pode mudar por movimentações. |
| RF07 | O saldo inicial maior que zero deve ser registrado como uma movimentação de entrada com a observação "Saldo inicial". |
| RF08 | O sistema deve permitir inativar e reativar produtos. |
| RF09 | O sistema deve impedir a exclusão de produtos que tenham movimentações e orientar o usuário a inativá-los. |
| RF10 | O sistema deve permitir filtrar a lista de produtos por texto (nome ou SKU), categoria, situação e estoque baixo. |
| RF11 | O sistema deve registrar entradas informando produto, quantidade, data e observação opcional. A entrada aumenta o saldo. |
| RF12 | O sistema deve registrar saídas informando produto, quantidade, data e motivo opcional. A saída reduz o saldo. |
| RF13 | O sistema não deve permitir saída maior que o saldo disponível. |
| RF14 | Cada movimentação deve registrar produto, tipo, quantidade, saldo após a movimentação, data informada, data e hora reais do registro e observação. |
| RF15 | O sistema deve permitir consultar o histórico com filtros por produto, categoria, tipo e período, com paginação. |
| RF16 | Movimentações não podem ser editadas nem excluídas. |
| RF17 | O sistema deve permitir estornar uma movimentação, criando a movimentação inversa com a mesma quantidade e referência à original. |
| RF18 | Cada movimentação pode ser estornada uma única vez, e um estorno não pode ser estornado. |
| RF19 | O sistema deve identificar produtos ativos com saldo igual ou inferior ao estoque mínimo e exibi-los em uma listagem específica, dos mais críticos para os menos críticos. |
| RF20 | O dashboard deve exibir total de produtos ativos, total de categorias, valor estimado do estoque pelo preço de custo, quantidade de produtos com estoque baixo, os 10 mais críticos e as 10 movimentações mais recentes. |
| RF21 | O sistema deve oferecer um relatório de movimentações por produto (entradas, saídas, variação, quantidade de movimentações e saldo atual), com filtros por produto, categoria e período. |
| RF22 | O sistema deve oferecer um relatório de estoque por categoria (produtos ativos, unidades e valor a custo), incluindo categorias sem produtos. |
| RF23 | O sistema deve exportar produtos em CSV com os mesmos filtros da listagem. |
| RF24 | O sistema deve exportar o histórico de movimentações em CSV com filtros por produto, categoria, tipo e período. |
| RF25 | O sistema deve pedir confirmação antes de operações destrutivas ou que afetem o estoque: exclusão, inativação, entrada, saída, estorno e cadastro com saldo inicial. |
| RF26 | O sistema deve exibir mensagens claras de sucesso e de erro. |
| RF27 | O usuário deve poder alternar entre tema claro e escuro, com a preferência preservada no navegador. |

## 4. Requisitos não funcionais

| ID | Requisito |
|---|---|
| RNF01 | Backend em Java 21 com Spring Boot 3, Spring Data JPA e Maven (com Maven Wrapper). |
| RNF02 | Persistência em SQLite, sem necessidade de instalar servidor de banco de dados. |
| RNF03 | O esquema do banco é versionado com Flyway e criado automaticamente na primeira execução. |
| RNF04 | Interface em HTML, CSS e JavaScript puro, sem frameworks nem etapa de build, servida pela própria aplicação. |
| RNF05 | A interface deve ser responsiva (computador, tablet e celular) e acessível por teclado. |
| RNF06 | Valores monetários usam `BigDecimal` no código e são guardados em centavos inteiros no banco. Não se usa `float` nem `double` para dinheiro. |
| RNF07 | A atualização do saldo e o registro da movimentação ocorrem na mesma transação. Se uma falhar, nenhuma é efetivada. |
| RNF08 | Movimentações simultâneas não podem causar saldo negativo nem perda de atualização. |
| RNF09 | Os dados são validados no backend e na interface. |
| RNF10 | O tratamento de erros é centralizado, e todas as respostas de erro da API seguem o mesmo formato JSON, com mensagens em português. |
| RNF11 | Os arquivos CSV usam UTF-8 com BOM, separador `;`, vírgula decimal e datas `dd/MM/yyyy`, e são protegidos contra injeção de fórmulas. |
| RNF12 | Os testes automatizados rodam pelo Maven, sem serviços externos. |
| RNF13 | Nenhuma credencial, banco local ou dado pessoal é versionado. |
| RNF14 | O código-fonte é publicado sob a licença MIT. |

## 5. Regras de negócio

| ID | Regra |
|---|---|
| RN01 | O SKU é gravado sem espaços nas pontas e em maiúsculas. Aceita letras, números, ponto, hífen, barra e sublinhado, com até 50 caracteres. |
| RN02 | O nome da categoria tem até 100 caracteres. O nome do produto tem até 150, e a descrição até 500. |
| RN03 | Estoque mínimo e quantidade inicial são inteiros maiores ou iguais a zero. |
| RN04 | Preços são maiores ou iguais a zero, com no máximo 2 casas decimais. |
| RN05 | A quantidade de uma movimentação é um número inteiro maior que zero. Valores fracionários, como `1.5`, são recusados. |
| RN06 | A data da movimentação é obrigatória e não pode ser futura. Datas retroativas são aceitas, e a data e hora reais do registro são gravadas à parte. |
| RN07 | O saldo de um produto nunca fica negativo. A saída só é aceita se `saldo ≥ quantidade`, verificado e aplicado em um único comando no banco. |
| RN08 | O saldo de um produto não pode passar de 999.999.999 unidades. |
| RN09 | Produtos inativos não aceitam entradas, saídas nem estornos. |
| RN10 | Produtos inativos não entram no dashboard, nos alertas de estoque baixo nem no valor do estoque. |
| RN11 | Um produto tem estoque baixo quando está ativo e seu saldo é **igual ou inferior** ao estoque mínimo. Com mínimo 0, o produto entra no alerta quando o saldo chega a 0. |
| RN12 | O estorno de uma entrada é uma saída, e o de uma saída é uma entrada, com a mesma quantidade, a data do dia e a observação "Estorno da movimentação #N", seguida do motivo, se informado. |
| RN13 | O estorno de uma entrada exige saldo suficiente, como qualquer saída. |
| RN14 | A edição de um produto não altera o saldo. Se duas edições concorrentes partirem da mesma versão do produto, a segunda é recusada. |
| RN15 | O valor do estoque é a soma de `saldo × preço de custo` dos produtos ativos, calculada com aritmética decimal exata. |
| RN16 | O período dos filtros é inclusivo, e a data inicial não pode ser posterior à final. |
| RN17 | Listas de produtos, categorias e relatórios seguem a ordem alfabética do português: acentos e maiúsculas não alteram a posição ("Água" antes de "borracha", que vem antes de "Zíper"). |

## 6. Exportações CSV

Todos os arquivos usam UTF-8 com BOM, separador `;`, linhas terminadas em CRLF, valores
monetários com vírgula decimal (`1234,50`) e datas no formato `dd/MM/yyyy`. Campos com `;`,
aspas ou quebra de linha ficam entre aspas, conforme a RFC 4180. Textos que começam com
`=`, `+`, `-` ou `@` recebem um apóstrofo na frente, para a planilha não interpretá-los como fórmula.

### 6.1 Produtos: `produtos-AAAA-MM-DD.csv`

| Coluna | Conteúdo |
|---|---|
| `ID` | Identificador do produto |
| `SKU`, `Nome`, `Descrição`, `Categoria` | Dados cadastrais |
| `Quantidade`, `Estoque mínimo` | Saldo atual e mínimo |
| `Preço de custo`, `Preço de venda` | Valores com 2 casas decimais |
| `Valor em estoque (custo)` | Saldo × preço de custo |
| `Situação` | `Ativo` ou `Inativo` |
| `Estoque baixo` | `Sim` ou `Não` |
| `Criado em`, `Atualizado em` | Data e hora (`dd/MM/yyyy HH:mm:ss`) |

Ordenação por nome. Aceita os filtros `search`, `categoryId`, `active` e `lowStock`.

### 6.2 Movimentações: `movimentacoes-AAAA-MM-DD.csv`

| Coluna | Conteúdo |
|---|---|
| `ID` | Identificador da movimentação |
| `Data` | Data informada pelo usuário |
| `Registrado em` | Data e hora reais do registro |
| `Tipo` | `Entrada` ou `Saída` |
| `SKU`, `Produto`, `Categoria` | Dados do produto |
| `Quantidade`, `Saldo após` | Quantidade movimentada e saldo resultante |
| `Observação` | Texto livre |
| `Estorno de` | ID da movimentação estornada, quando a linha é um estorno |

Ordem cronológica (data informada e, depois, ordem de registro), como um extrato. Aceita os
filtros `productId`, `categoryId`, `type`, `from` e `to`.

## 7. Critérios de aceitação

| ID | Critério |
|---|---|
| CA01 | Cadastrar uma categoria com o nome de outra já existente, mesmo com outra caixa ("PAPELARIA" × "Papelaria"), exibe "Já existe uma categoria com o nome ...". |
| CA02 | Excluir uma categoria com produtos exibe "Não é possível excluir a categoria ...: ela possui N produto(s) associado(s)." |
| CA03 | Cadastrar um produto com SKU já usado, mesmo com outra caixa, exibe "Já existe um produto com o SKU ...". |
| CA04 | Cadastrar um produto com quantidade inicial 10 cria o produto com saldo 10 e uma entrada "Saldo inicial" de 10 no histórico. |
| CA05 | Registrar uma entrada de 5 em um produto com saldo 10 resulta em saldo 15 e em uma movimentação com "saldo após" 15. |
| CA06 | Registrar uma saída de 11 em um produto com saldo 10 exibe "Saldo insuficiente ...: disponível 10, solicitado 11." e não altera o saldo nem o histórico. |
| CA07 | Uma saída de todo o saldo deixa o produto com saldo 0 e o marca como estoque baixo. |
| CA08 | Com 20 saídas simultâneas de 5 unidades sobre um saldo de 50, exatamente 10 são aceitas e o saldo final é 0. |
| CA09 | Se a gravação da movimentação falhar depois da atualização do saldo, o saldo volta ao valor anterior. |
| CA10 | Estornar uma entrada de 5 cria uma saída de 5 e marca a original como "Estornada". Uma segunda tentativa de estorno exibe "Esta movimentação já foi estornada." |
| CA11 | Excluir um produto com movimentações exibe a orientação para inativá-lo. Um produto sem movimentações é excluído. |
| CA12 | Um produto inativo não aceita movimentações e não aparece no dashboard nem nos alertas. |
| CA13 | O dashboard mostra valor de estoque `0,30` para 3 unidades com custo `0,10`, sem erro de arredondamento. |
| CA14 | O CSV de produtos abre no Excel com acentos corretos, colunas separadas e valores como `1,50`. |
| CA15 | Um produto chamado `=1+1` aparece no CSV como texto (`'=1+1`), e não como fórmula. |
| CA16 | Filtrar o histórico com data inicial posterior à final exibe "A data inicial não pode ser posterior à data final." |
| CA17 | A interface funciona em larguras de celular (≥ 360 px), e o tema escolhido continua ao recarregar a página. |
| CA18 | `mvnw verify` executa todos os testes com sucesso. |

## 8. Restrições e premissas

- Java 21 disponível na máquina. O Maven é baixado automaticamente pelo Maven Wrapper.
- Aplicação de uso local, sem autenticação, com volume de dados de pequena empresa.
- O SQLite aceita um escritor por vez. Por isso o pool de conexões tem tamanho 1, e as transações de escrita são serializadas.
- Moeda: real (R$). Datas e números seguem o padrão brasileiro na interface e nos CSVs.
