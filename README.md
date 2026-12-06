# Stock Manager

Sistema web de controle de estoque para pequenas empresas: cadastro de produtos e categorias,
entradas e saídas, histórico rastreável, alertas de estoque mínimo, dashboard e relatórios
com exportação em CSV.

O projeto faz parte de um portfólio e foca em **regras de negócio** e **consistência
transacional**:
- o saldo nunca fica negativo, mesmo com operações simultâneas;
- todo saldo tem origem no histórico;
- movimentações não podem ser alteradas: correções são feitas por estorno.

![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot 3.3](https://img.shields.io/badge/Spring%20Boot-3.3-6db33f)
![SQLite](https://img.shields.io/badge/SQLite-embutido-003b57)
![Licença MIT](https://img.shields.io/badge/licen%C3%A7a-MIT-blue)

## Funcionalidades

- **Produtos:**
  - cadastro com SKU único, categoria, estoque mínimo e preços de custo e venda;
  - edição, inativação, reativação e exclusão (bloqueada se houver movimentações);
  - filtros por texto, categoria, situação e estoque baixo.
- **Categorias:** cadastro com nome único e exclusão bloqueada quando há produtos associados.
- **Entradas e saídas:**
  - cada uma atualiza o saldo e registra a movimentação na mesma transação;
  - saída maior que o saldo é recusada;
  - datas retroativas são permitidas, e a data e hora reais do registro também são gravadas.
- **Saldo inicial rastreável:** a quantidade informada no cadastro vira uma entrada "Saldo inicial" no histórico.
- **Histórico imutável:** filtros por produto, categoria, tipo e período, com paginação. Não há edição nem exclusão de movimentações.
- **Estorno:** cria a movimentação compensatória e mantém a original no histórico. Cada movimentação só pode ser estornada uma vez.
- **Alertas de estoque mínimo:** destaque no dashboard e listagem dedicada, dos mais críticos para os menos.
- **Dashboard:**
  - produtos ativos, categorias e valor do estoque a custo;
  - produtos com estoque baixo e movimentações recentes.
- **Relatórios:**
  - resumo de entradas e saídas por produto e período;
  - estoque por categoria.
- **Exportação CSV** de produtos e movimentações, pronta para o Excel em português: UTF-8 com BOM, `;` e vírgula decimal, com proteção contra injeção de fórmulas.
- **Interface:**
  - responsiva, com menu em gaveta e tabelas que viram cartões no celular;
  - tema claro e escuro;
  - confirmação antes de toda operação que afeta o estoque.

## Tecnologias

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 3.3 (Web, Data JPA, Validation) |
| Banco de dados | SQLite (`sqlite-jdbc` + dialeto `hibernate-community-dialects`) |
| Migrações | Flyway |
| Interface | HTML, CSS e JavaScript puro (módulos ES), sem frameworks nem build |
| Testes | JUnit 5, Spring Boot Test, MockMvc, AssertJ |
| Build | Maven (com Maven Wrapper) |

## Destaques técnicos

- **Sem condição de corrida no saldo:**
  - a saída é um único `UPDATE ... SET quantity = quantity - :qtd WHERE id = :id AND quantity >= :qtd`;
  - a verificação e a alteração acontecem no mesmo comando, e um `CHECK (quantity >= 0)` no banco é a última barreira;
  - há um teste com 20 threads disputando o mesmo saldo.
- **Atomicidade:**
  - saldo e movimentação são gravados na mesma transação;
  - um teste força a falha do `INSERT` da movimentação depois do `UPDATE` do saldo e confere o rollback.
- **Imutabilidade em três camadas:**
  - a API não tem `PUT` nem `DELETE` para movimentações;
  - a entidade é `@Immutable`;
  - triggers no SQLite rejeitam `UPDATE` e `DELETE`.
- **Dinheiro exato:** `BigDecimal` no código e centavos inteiros no banco, sem `float` ou `double`.
- **Erros padronizados:** um `@RestControllerAdvice` central devolve `{status, message, fieldErrors}` em português, sem expor detalhes internos.

A explicação completa está em [docs/ARQUITETURA.md](docs/ARQUITETURA.md).

## Requisitos para execução

- **JDK 21.** Verifique com `java -version`.
- Não é preciso instalar Maven nem banco de dados: o Maven Wrapper baixa o Maven, e o SQLite é embutido.
- Acesso à internet na primeira compilação, para baixar as dependências.

## Como executar

```bash
git clone https://github.com/ubaldomattos/stock-manager.git
cd stock-manager
```

```powershell
# Windows
.\mvnw.cmd spring-boot:run
```

```bash
# Linux / macOS
./mvnw spring-boot:run
```

Abra <http://localhost:8080>. O banco é criado automaticamente em `data/stock-manager.db`.
Para começar, cadastre uma categoria e depois os produtos.

Para gerar e executar o JAR:

```bash
./mvnw clean package
java -jar target/stock-manager-0.1.0-SNAPSHOT.jar
```

### Configuração (opcional)

| Variável de ambiente | Padrão | Descrição |
|---|---|---|
| `STOCK_MANAGER_DB` | `./data/stock-manager.db` | Caminho do arquivo SQLite. A pasta precisa existir. |
| `SERVER_PORT` | `8080` | Porta HTTP |

Mais detalhes e a solução de problemas comuns estão em [docs/INSTALACAO.md](docs/INSTALACAO.md).

## Como executar os testes

```powershell
.\mvnw.cmd verify      # Windows
./mvnw verify          # Linux / macOS
```

São 94 testes automatizados, que usam SQLite em memória e não dependem de serviços externos. Eles cobrem:

- cadastro e validação de categorias e produtos, incluindo SKU e nome duplicados;
- entradas, saídas, saída maior que o saldo, estorno e imutabilidade do histórico;
- atomicidade da transação e concorrência, com 20 saídas simultâneas;
- alertas de estoque mínimo, dashboard e valores monetários exatos;
- filtros, relatórios e exportação CSV (formato, escape e proteção contra fórmulas);
- entrega da interface web.

## Estrutura do projeto

```
stock-manager/
├── docs/                           # requisitos, arquitetura, instalação e manual do usuário
├── src/main/java/br/com/stockmanager/
│   ├── category/                   # categorias: entidade, controller, service, repository, DTOs
│   ├── product/                    # produtos, filtros e atualização atômica do saldo
│   ├── movement/                   # entradas, saídas, estornos e histórico
│   ├── dashboard/                  # indicadores do painel
│   ├── report/                     # relatórios e geração de CSV
│   └── common/                     # erros padronizados, paginação, conversor monetário
├── src/main/resources/
│   ├── application.yml
│   ├── db/migration/               # esquema do banco (Flyway)
│   └── static/                     # interface web (HTML, CSS, JS)
├── src/test/java/...               # testes automatizados
├── mvnw, mvnw.cmd, .mvn/           # Maven Wrapper
└── pom.xml
```

## API REST

A interface consome uma API JSON em `/api`. Rotas principais:

| Recurso | Rotas |
|---|---|
| Categorias | `GET/POST /api/categories`, `GET/PUT/DELETE /api/categories/{id}` |
| Produtos | `GET/POST /api/products`, `GET/PUT/DELETE /api/products/{id}`, `PATCH /api/products/{id}/status`, `GET /api/products/low-stock` |
| Movimentações | `GET /api/movements`, `GET /api/movements/{id}`, `POST /api/movements/entries`, `POST /api/movements/exits`, `POST /api/movements/{id}/reversal` |
| Dashboard | `GET /api/dashboard` |
| Relatórios | `GET /api/reports/movement-summary`, `GET /api/reports/stock-by-category`, `GET /api/reports/products.csv`, `GET /api/reports/movements.csv` |

Parâmetros, códigos de status e formato de erro: [docs/ARQUITETURA.md](docs/ARQUITETURA.md#6-api-rest).

## Capturas de tela

Capturas com dados fictícios.

**Dashboard:** indicadores, alertas de estoque baixo e movimentações recentes.

| Tema claro | Tema escuro |
|---|---|
| ![Dashboard no tema claro](docs/imagens/dashboard-claro.png) | ![Dashboard no tema escuro](docs/imagens/dashboard-escuro.png) |

**Produtos:** filtros, etiqueta de estoque baixo e ações por linha.

![Lista de produtos](docs/imagens/produtos.png)

**Movimentações:** histórico imutável com estorno.

![Histórico de movimentações](docs/imagens/movimentacoes.png)

**Relatórios:** resumo por período e estoque por categoria.

![Relatórios](docs/imagens/relatorios.png)

**Celular:** menu recolhido e tabelas em cartões.

<img src="docs/imagens/mobile.png" alt="Lista de produtos no celular" width="320">

## Documentação

| Documento | Conteúdo |
|---|---|
| [Requisitos](docs/REQUISITOS.md) | Requisitos funcionais e não funcionais, regras de negócio e critérios de aceitação |
| [Arquitetura](docs/ARQUITETURA.md) | Camadas, modelo de dados, API, consistência e decisões técnicas |
| [Instalação](docs/INSTALACAO.md) | Pré-requisitos, configuração, execução e solução de problemas |
| [Manual do usuário](docs/MANUAL_USUARIO.md) | Uso de cada tela, estornos, alertas, relatórios e exportações |

## Limitações conhecidas

- **Sem autenticação:** a aplicação se destina a uso local, por um único estabelecimento.
- **Valor do estoque:** usa o preço de custo atual do produto, e não custo médio ponderado.
- **Escritas serializadas:** o SQLite aceita um escritor por vez, então as gravações acontecem uma de cada vez. Isso é adequado ao volume de uma pequena empresa.

## Licença

Distribuído sob a licença MIT. Veja [LICENSE](LICENSE).
