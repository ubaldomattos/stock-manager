# Manual de Instalação: Stock Manager

Este guia leva você do zero até a aplicação rodando em `http://localhost:8080`. Não é
preciso instalar banco de dados nem Maven: o SQLite é embutido, o arquivo do banco é criado
automaticamente, e o Maven é baixado pelo Maven Wrapper incluído no projeto.

## 1. Pré-requisitos

| Item | Versão | Como verificar |
|---|---|---|
| JDK (Java Development Kit) | **21** | `java -version` e `javac -version` |
| Git (opcional, para clonar) | qualquer | `git --version` |
| Navegador | Chrome, Edge, Firefox ou Safari recentes | n/a |

O Maven 3.9.9 e as dependências do projeto são baixados da internet (Maven Central) só na
primeira compilação. Depois disso, a aplicação funciona offline.

## 2. Instalação do Java 21 (se necessário)

Se `java -version` não mostrar a versão 21, instale um JDK 21:

**Windows**

1. Baixe o instalador do JDK 21 (Eclipse Temurin: <https://adoptium.net/temurin/releases/?version=21>, ou Oracle JDK).
2. Execute o instalador e marque a opção para configurar `JAVA_HOME` e o `PATH`.
3. Ou, pelo terminal: `winget install EclipseAdoptium.Temurin.21.JDK`.
4. Abra um **novo** terminal e confirme com `java -version`.

**Linux (Debian/Ubuntu)**

```bash
sudo apt update && sudo apt install openjdk-21-jdk
```

**macOS (Homebrew)**

```bash
brew install openjdk@21
```

Se houver mais de um JDK instalado, aponte a variável `JAVA_HOME` para a pasta do JDK 21.

## 3. Obtendo o código

```bash
git clone https://github.com/ubaldomattos/stock-manager.git
cd stock-manager
```

Outra opção é baixar o ZIP pelo GitHub (botão **Code → Download ZIP**) e extraí-lo.

## 4. Configuração

Nenhuma configuração é obrigatória. Para personalizar, use variáveis de ambiente ou
argumentos de linha de comando:

| Variável | Argumento equivalente | Padrão | Descrição |
|---|---|---|---|
| `STOCK_MANAGER_DB` | n/a | `./data/stock-manager.db` | Caminho do arquivo SQLite |
| `SERVER_PORT` | `--server.port=9090` | `8080` | Porta HTTP |

Exemplos:

```powershell
# Windows PowerShell
$env:STOCK_MANAGER_DB = "C:\dados\stock-manager.db"
$env:SERVER_PORT = "9090"
```

```bash
# Linux / macOS
export STOCK_MANAGER_DB=/home/usuario/dados/stock-manager.db
export SERVER_PORT=9090
```

A aplicação cria automaticamente apenas a pasta padrão `data/`. Se você usar outro caminho
em `STOCK_MANAGER_DB`, a pasta indicada precisa existir.

## 5. Compilação

Na pasta do projeto:

```powershell
# Windows
.\mvnw.cmd clean package
```

```bash
# Linux / macOS
./mvnw clean package
```

Esse comando baixa as dependências, compila, executa os testes automatizados e gera
`target/stock-manager-0.1.0-SNAPSHOT.jar`. Para compilar sem rodar os testes, acrescente
`-DskipTests`.

Se o Maven já estiver instalado, `mvn` funciona no lugar de `mvnw`.

## 6. Execução

**Opção A: pelo Maven (desenvolvimento)**

```powershell
.\mvnw.cmd spring-boot:run        # Windows
./mvnw spring-boot:run            # Linux / macOS
```

**Opção B: pelo JAR gerado**

```bash
java -jar target/stock-manager-0.1.0-SNAPSHOT.jar
```

Quando aparecer no console a linha `Started StockManagerApplication`, abra
<http://localhost:8080> no navegador. Para encerrar, pressione `Ctrl + C` no terminal.

No primeiro acesso o sistema está vazio. Comece cadastrando uma categoria e, depois, os produtos.

### Executando os testes

```powershell
.\mvnw.cmd verify                 # Windows
./mvnw verify                     # Linux / macOS
```

Os testes usam bancos SQLite **em memória**. Nenhum arquivo é criado, e o banco da aplicação
não é alterado.

## 7. Localização do banco SQLite

- Padrão: `data/stock-manager.db`, relativo à pasta de onde a aplicação foi iniciada.
- O arquivo, as tabelas, as restrições e os triggers são criados na primeira execução pelo Flyway. Os dados permanecem entre reinicializações.
- Um arquivo temporário `stock-manager.db-journal` pode aparecer durante gravações. Ele faz parte do funcionamento normal do SQLite.
- Para começar do zero, encerre a aplicação e apague o arquivo `.db`.
- Para fazer backup, encerre a aplicação e copie o arquivo `.db`.
- Para inspecionar os dados, use qualquer cliente SQLite (por exemplo, DB Browser for SQLite). Os valores monetários estão em centavos (`cost_price_cents`, `sale_price_cents`).

A pasta `data/` e os arquivos `*.db` estão no `.gitignore` e não são versionados.

## 8. Solução de problemas comuns

| Sintoma | Causa provável | Solução |
|---|---|---|
| `release version 21 not supported` ou `invalid target release: 21` | O build está usando um JDK antigo | Aponte `JAVA_HOME` para o JDK 21 e abra um novo terminal. |
| `JAVA_HOME not found` ao rodar `mvnw` | `JAVA_HOME` não definido | Defina `JAVA_HOME` com a pasta do JDK 21 ou garanta que `java` está no `PATH`. |
| `Port 8080 was already in use` | Outra aplicação usa a porta | Execute com `--server.port=9090` ou `SERVER_PORT=9090`. |
| `[SQLITE_BUSY] The database file is locked` | Duas instâncias usando o mesmo banco | Encerre a outra instância ou use outro `STOCK_MANAGER_DB`. |
| `path to '...' does not exist` ao iniciar | A pasta de `STOCK_MANAGER_DB` não existe | Crie a pasta antes de iniciar. |
| Falha ao baixar o Maven ou as dependências | Sem internet, proxy ou firewall corporativo | Verifique a conexão. Em rede corporativa, configure o proxy no `~/.m2/settings.xml`. |
| `mvn clean` falha com "Failed to delete ... target" | Outro processo (antivírus, OneDrive, IDE) bloqueia a pasta `target` | Feche o processo ou pause a sincronização e rode de novo. Evite manter o projeto em pasta sincronizada. |
| A interface mostra "Não foi possível conectar ao servidor" | A aplicação foi encerrada ou reiniciada | Inicie a aplicação e recarregue a página. |
| CSV com colunas juntas ou acentos estranhos no Excel | O Excel não reconheceu o formato | Os arquivos já usam UTF-8 com BOM e `;`. Se ainda assim falhar, use **Dados → De Texto/CSV**, com origem **UTF-8** e delimitador **Ponto e vírgula**. |
| Acentos estranhos no console do Windows | O console não está em UTF-8 | Afeta apenas a exibição do log. Rode `chcp 65001` antes de iniciar. |
| Migração Flyway falhou após editar o SQL | O banco existente tem um *checksum* diferente | Não edite migrações já aplicadas: crie uma nova `V2__...sql`. Em desenvolvimento, apague o banco. |
