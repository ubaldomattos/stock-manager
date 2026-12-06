# Documento de Arquitetura: Stock Manager

## 1. Visão geral

O Stock Manager é um **monólito em camadas** com Spring Boot. O backend expõe uma API REST
em `/api/**` e serve, na mesma aplicação, uma interface web estática (HTML, CSS e JavaScript
puro com módulos ES). O banco é um arquivo SQLite local, com o esquema versionado pelo Flyway.

```mermaid
flowchart LR
    U[Navegador<br/>HTML + CSS + JS modules] -->|fetch JSON / CSV| C[Controllers REST<br/>/api/**]
    U -->|GET /, /js, /css| ST[Recursos estáticos<br/>static/]
    C --> S[Services<br/>regras de negócio e transações]
    S --> R[(Repositories<br/>Spring Data JPA)]
    S --> CSV[CsvWriter]
    C --> H[GlobalExceptionHandler]
    R --> DB[(SQLite<br/>data/stock-manager.db)]
    F[Flyway] -->|migrações| DB
```

## 2. Tecnologias e justificativas

| Tecnologia | Uso | Justificativa |
|---|---|---|
| Java 21 | Linguagem | Versão LTS exigida. O projeto usa records, `switch` com expressões, text blocks e `Math.clamp`. |
| Spring Boot 3.3 | Framework | Configuração automática, injeção de dependência, MVC, validação e transações. |
| Spring Data JPA / Hibernate 6 | Persistência | Repositórios declarativos, `Specification` para filtros combináveis e consultas JPQL. |
| `sqlite-jdbc` + `hibernate-community-dialects` | Banco | O SQLite dispensa instalação. O dialeto do SQLite para Hibernate 6 fica no módulo *community*. |
| Flyway | Versionamento do esquema | O esquema, as restrições e os triggers ficam explícitos em SQL e são aplicados na primeira execução. |
| HikariCP (pool = 1) | Conexões | O SQLite aceita um escritor por vez. Uma conexão serializa as escritas e evita erros de bloqueio. |
| Bean Validation | Validação | Regras de formato declaradas nos DTOs, com mensagens em português. |
| HTML + CSS + JavaScript (ES modules) | Interface | Sem framework e sem etapa de build. Tudo sai no mesmo JAR. |
| JUnit 5, AssertJ, MockMvc | Testes | Padrão do ecossistema Spring. Os testes usam SQLite em memória. |
| Maven Wrapper | Build | O projeto compila sem Maven instalado (`mvnw` / `mvnw.cmd`). |

Não há dependências de front-end nem bibliotecas além das listadas no `pom.xml`.

## 3. Organização dos pacotes

O código é organizado **por funcionalidade**. Cada pacote reúne controller, service,
repository, entidade e DTOs da sua área.

```
br.com.stockmanager
├── StockManagerApplication         # ponto de entrada; cria a pasta data/
├── category/                       # Category, CategoryController, CategoryService, CategoryRepository, dto/
├── product/                        # Product, ProductController, ProductService, ProductRepository,
│                                   # ProductSpecifications, StockCost, dto/
├── movement/                       # StockMovement, MovementType, StockMovementController,
│                                   # StockMovementService, StockMovementRepository,
│                                   # MovementSpecifications, dto/
├── dashboard/                      # DashboardController, DashboardService, dto/
├── report/                         # ReportController, ReportService, CsvWriter, dto/
└── common/
    ├── dto/                        # PageResponse
    ├── exception/                  # exceções de negócio, ErrorResponse, GlobalExceptionHandler
    ├── persistence/                # MoneyConverter (BigDecimal ⇄ centavos)
    └── text/                       # PortugueseOrder (ordem alfabética pt-BR)

src/main/resources
├── application.yml
├── db/migration/V1__initial_schema.sql
└── static/                         # index.html, css/, js/ (app, api, ui, pages/)
```

Dependências entre pacotes: `dashboard` e `report` dependem de `product`, `category` e
`movement`. `product` e `movement` dependem um do outro, porque o cadastro do produto grava a
movimentação de saldo inicial e a movimentação altera o saldo do produto. As regras ficam nos
services. Os controllers apenas recebem a requisição, validam o DTO e delegam.

## 4. Responsabilidades das principais classes

| Classe | Responsabilidade |
|---|---|
| `CategoryService` | CRUD de categorias, unicidade do nome e bloqueio de exclusão com produtos. |
| `ProductService` | CRUD de produtos, normalização e unicidade do SKU, saldo inicial como movimentação, inativação, bloqueio de exclusão com movimentações e listagem de estoque baixo. |
| `ProductRepository` | Consultas de produto e os dois `UPDATE` atômicos de saldo (`increaseQuantity` e `decreaseQuantity`). |
| `ProductSpecifications` | Filtros combináveis de produto (texto, categoria, situação e estoque baixo). |
| `StockMovementService` | Entradas, saídas, estornos, histórico paginado e movimentações recentes. É a única classe que altera saldo depois do cadastro. |
| `StockMovementRepository` | Histórico com `Specification`, lista para exportação e consulta agregada do resumo por produto. |
| `MovementSpecifications` | Filtros do histórico (produto, categoria, tipo e período). |
| `StockMovement` | Entidade imutável: sem setters, com `@Immutable` e colunas `updatable = false`. |
| `DashboardService` | Indicadores do painel. Calcula o valor do estoque em Java com `BigDecimal`. |
| `ReportService` | Relatórios em JSON e geração dos CSVs. |
| `CsvWriter` | Monta o CSV: BOM, separador, escape RFC 4180, proteção contra fórmulas e formatação brasileira. |
| `MoneyConverter` | Converte `BigDecimal` para centavos (`INTEGER`) ao gravar e de volta ao ler. |
| `PortugueseOrder` | Ordem alfabética do português (`Collator` pt-BR) para listas de produtos, categorias e relatórios. |
| `GlobalExceptionHandler` | Converte exceções no formato `ErrorResponse` com o status HTTP adequado e registra no log os erros inesperados. |

## 5. Modelo de dados

```mermaid
erDiagram
    CATEGORY ||--o{ PRODUCT : agrupa
    PRODUCT ||--o{ STOCK_MOVEMENT : movimenta
    STOCK_MOVEMENT |o--o| STOCK_MOVEMENT : "estorna"
    CATEGORY {
        integer id PK
        text name UK "COLLATE NOCASE"
        text created_at
    }
    PRODUCT {
        integer id PK
        text name
        text sku UK "COLLATE NOCASE"
        text description
        integer category_id FK
        integer quantity "CHECK >= 0"
        integer min_stock "CHECK >= 0"
        integer cost_price_cents "CHECK >= 0"
        integer sale_price_cents "CHECK >= 0"
        integer active "0 ou 1"
        integer version "bloqueio otimista"
        text created_at
        text updated_at
    }
    STOCK_MOVEMENT {
        integer id PK
        integer product_id FK
        text type "IN | OUT"
        integer quantity "CHECK > 0"
        integer balance_after "CHECK >= 0"
        text movement_date
        text created_at
        text note
        integer reverses_id FK,UK
    }
```

- **Dinheiro em centavos:** `cost_price_cents` e `sale_price_cents` são `INTEGER`. O tipo `REAL` do SQLite usa ponto flutuante e perderia precisão.
- **Datas como texto ISO-8601:** o driver usa `date_class=TEXT`, o que deixa as datas legíveis e ordenáveis.
- **Restrições no banco** (a última barreira, caso uma regra do serviço falhe):
  - `CHECK (quantity >= 0)` no produto;
  - `CHECK (quantity > 0)` e `CHECK (balance_after >= 0)` na movimentação;
  - `UNIQUE (reverses_id)`, para que cada movimentação seja estornada uma só vez;
  - chaves estrangeiras ativadas com `foreign_keys=on`.
- **Triggers** `trg_movement_no_update` e `trg_movement_no_delete` rejeitam `UPDATE` e `DELETE` em `stock_movement`, mesmo fora da aplicação.
- **Índices:** `product(category_id)`, `stock_movement(product_id, movement_date)` e `stock_movement(created_at)`.
- O esquema está em `src/main/resources/db/migration/V1__initial_schema.sql`. O Hibernate não altera o esquema (`ddl-auto=none`).

## 6. API REST

Todas as respostas são JSON, exceto os CSVs. Os erros seguem o formato:

```json
{ "status": 400, "message": "Há campos inválidos. Corrija-os e tente novamente.",
  "fieldErrors": { "sku": "O SKU é obrigatório." } }
```

| Status | Quando |
|---|---|
| 400 | Campo inválido, JSON malformado ou parâmetro com tipo errado |
| 404 | Recurso ou rota inexistente |
| 405 | Método não permitido (ex.: `PUT` ou `DELETE` em movimentação) |
| 409 | Conflito: nome ou SKU duplicado, vínculo existente, estorno repetido ou edição concorrente |
| 422 | Regra de negócio: saldo insuficiente, produto inativo, período inválido etc. |
| 500 | Erro inesperado (detalhes apenas no log) |

### Rotas

| Método e rota | Descrição |
|---|---|
| `GET /api/categories` | Lista as categorias por nome |
| `POST /api/categories` | Cria uma categoria |
| `GET` / `PUT` / `DELETE /api/categories/{id}` | Consulta, edita ou exclui |
| `GET /api/products?search=&categoryId=&active=&lowStock=` | Lista os produtos com filtros |
| `GET /api/products/low-stock` | Produtos com estoque baixo, mais críticos primeiro |
| `POST /api/products` | Cria um produto (aceita `initialQuantity`) |
| `GET` / `PUT` / `DELETE /api/products/{id}` | Consulta, edita (sem quantidade) ou exclui |
| `PATCH /api/products/{id}/status` | Inativa ou reativa (`{"active": false}`) |
| `GET /api/movements?productId=&categoryId=&type=&from=&to=&page=&size=` | Histórico paginado (padrão 20, máximo 200 por página) |
| `GET /api/movements/{id}` | Consulta uma movimentação |
| `POST /api/movements/entries` | Registra uma entrada |
| `POST /api/movements/exits` | Registra uma saída |
| `POST /api/movements/{id}/reversal` | Estorna (`{"note": "motivo"}`, opcional) |
| `GET /api/dashboard` | Indicadores do painel |
| `GET /api/reports/movement-summary?productId=&categoryId=&from=&to=` | Resumo de movimentações por produto |
| `GET /api/reports/stock-by-category` | Estoque por categoria |
| `GET /api/reports/products.csv?...` | CSV de produtos |
| `GET /api/reports/movements.csv?...` | CSV de movimentações |

## 7. Consistência transacional e concorrência

Este é o ponto central do projeto. Uma saída passa pelos passos abaixo.

```mermaid
sequenceDiagram
    actor Usuário
    participant B as Navegador
    participant C as StockMovementController
    participant S as StockMovementService
    participant P as ProductRepository
    participant M as StockMovementRepository
    participant DB as SQLite

    Usuário->>B: confirma a saída
    B->>C: POST /api/movements/exits
    C->>S: registerExit(request) [@Transactional]
    S->>P: decreaseQuantity(id, qtd)
    P->>DB: UPDATE product SET quantity = quantity - :qtd<br/>WHERE id = :id AND active AND quantity >= :qtd
    alt nenhuma linha afetada
        S->>P: findById: descobre o motivo
        S-->>C: BusinessRuleException (saldo insuficiente / inativo)
        C-->>B: 422 + mensagem
    else 1 linha afetada
        S->>P: findById: lê o saldo resultante
        S->>M: save(movimentação com balance_after)
        M->>DB: INSERT stock_movement
        S-->>C: commit
        C-->>B: 201 + movimentação
    end
```

**Por que o saldo nunca fica negativo, mesmo com requisições simultâneas**

1. **UPDATE condicional e atômico.** A verificação (`quantity >= :qtd`) e a alteração acontecem no mesmo comando SQL. Não existe o padrão "ler o saldo em Java, subtrair e gravar", que abriria espaço para duas saídas lerem o mesmo saldo e as duas passarem.
2. **Escritas serializadas.** O SQLite aceita um escritor por vez, e o pool tem uma única conexão. As transações de escrita rodam uma depois da outra.
3. **CHECK no banco.** `quantity >= 0` rejeita qualquer saldo negativo, mesmo vindo de fora da aplicação.

**Por que saldo e histórico nunca divergem**

- O `UPDATE` do saldo e o `INSERT` da movimentação ficam na mesma transação (`@Transactional`). Se o `INSERT` falhar, o `UPDATE` é desfeito.
- `balance_after` é lido depois do `UPDATE`, dentro da mesma transação, e por isso é sempre o saldo resultante daquela operação.

**Edição concorrente de produto**

- A coluna `quantity` é `updatable = false` na entidade. Editar um produto nunca regrava um saldo lido antes.
- A coluna `version` (`@Version`) recusa a segunda de duas edições baseadas na mesma versão (409). Os `UPDATE` de saldo também incrementam a versão.

**Como isso é testado**

- `StockMovementConcurrencyTest`:
  - 20 threads disputam 50 unidades, e exatamente 10 saídas são aceitas.
  - 50 operações mistas são verificadas movimentação por movimentação.
- `StockMovementAtomicityTest`: um trigger de teste faz o `INSERT` falhar depois do `UPDATE`, e o teste confere que o saldo é revertido.

## 8. Imutabilidade e rastreabilidade das movimentações

- A API não expõe `PUT` nem `DELETE` para movimentações, e essas chamadas recebem 405.
- A entidade `StockMovement` não tem setters e é `@Immutable`.
- Os triggers do banco rejeitam `UPDATE` e `DELETE` em `stock_movement`.
- O saldo inicial de um produto é uma entrada "Saldo inicial". Assim, todo saldo pode ser reconstruído somando o histórico.
- Correções são feitas por **estorno**: uma nova movimentação, de tipo oposto, com `reverses_id` apontando para a original. A restrição `UNIQUE (reverses_id)` impede um segundo estorno, mesmo em requisições simultâneas.

## 9. Interface web

```
static/
├── index.html              # casca: menu lateral, barra superior, área de conteúdo
├── css/styles.css          # tema claro/escuro por variáveis CSS; layout responsivo
└── js/
    ├── theme-init.js       # aplica o tema antes da primeira pintura
    ├── app.js              # roteamento por hash (#/produtos), menu e tema
    ├── api.js              # fetch com tratamento de erro (ApiError) e download de arquivos
    ├── ui.js               # template html`` com escape, formatação, avisos, diálogos e validação
    └── pages/              # dashboard, products, categories, movements, reports, movement-dialog
```

- **Segurança:** toda interpolação no template `html\`...\`` é escapada. Nomes de produto ou observações não conseguem injetar HTML ou script. Não há scripts inline.
- **Validação em duas camadas:** atributos HTML (`required`, `min`, `step`, `pattern`) com mensagens em português dão retorno imediato. Os erros por campo devolvidos pela API (`fieldErrors`) aparecem no campo correspondente.
- **Dinheiro:** os preços são enviados como texto para o backend convertê-los direto em `BigDecimal`, sem passar por `float`.
- **Responsividade:** abaixo de 860 px, o menu vira gaveta. Abaixo de 720 px, as tabelas viram cartões com o nome de cada coluna.

## 10. Decisões arquiteturais

| Decisão | Motivo | Alternativa descartada |
|---|---|---|
| UPDATE condicional atômico para o saldo | Elimina a condição de corrida sem bloqueios explícitos. | Ler, calcular em Java e gravar com bloqueio pessimista. |
| Saldo inicial como movimentação | Todo saldo tem origem no histórico. | Gravar a quantidade direto no produto. |
| Estorno em vez de edição ou exclusão | Preserva a rastreabilidade. | Permitir editar movimentações. |
| Proibir estorno de estorno | Evita cadeias confusas no histórico. A correção de um estorno é uma nova movimentação. | Estornos encadeados. |
| Centavos inteiros no banco | Precisão exata no SQLite. | `REAL` ou texto decimal. |
| Valor do estoque calculado em Java | No SQLite, a multiplicação de inteiros grandes pode virar ponto flutuante sem aviso. | `SUM(quantity * cost)` no banco. |
| Flyway com `ddl-auto=none` | Esquema, restrições e triggers explícitos e versionados. A validação do Hibernate recusaria tipos equivalentes do SQLite (`INTEGER` × `BIGINT`). | `ddl-auto=update` ou `validate`. |
| Pool de conexões de tamanho 1 | Limitação de escrita do SQLite. | Pool padrão (10), com erros "database is locked". |
| CSV gerado em memória | Um erro de validação sai como JSON 422, e não como arquivo cortado. O volume é de pequena empresa. | `StreamingResponseBody`. |
| Front-end sem framework | Sem build separado e sem dependências. Simples de entender e manter. | React, Angular ou Vue. |
| Ordenação por nome feita em Java | O SQLite ordena por código de caractere ("Água" depois de "Zebra"). O `Collator` pt-BR trata acentos e maiúsculas como o usuário espera. | `ORDER BY name` no banco, ou uma *collation* personalizada no SQLite. |
| Pacotes por funcionalidade | Cada área fica coesa e fácil de localizar. | Pacotes por camada (`controller/`, `service/`...). |

## 11. Possíveis evoluções

- Autenticação e trilha de auditoria por usuário.
- Custo médio ponderado, calculado a partir do custo de cada entrada.
- Múltiplos depósitos, com transferência entre eles.
- Exportação em streaming para históricos muito grandes.
- Importação de produtos por CSV.
- Troca do SQLite por PostgreSQL, alterando apenas o DataSource, o dialeto e as migrações. O `UPDATE` condicional continua válido.
