# Quinas
Compilador da linguagem Quinas (UFS -- Compiladores 2026.2).

## Pré-requisitos

Para compilar e executar o projeto, é necessário ter instalado:

- Java, com os comandos `java` e `javac` disponíveis no `PATH`;
- Bash;
- o arquivo `lib/sablecc.jar`, usado para gerar o lexer e o parser.

## Build

O script `build.sh` gera os analisadores a partir de `src/quinas.sable` e compila todas as classes Java:

```bash
./build.sh
```

## Execução

O script `run.sh` executa a classe principal `quinas.Main`:

```bash
./run.sh codigos/programa1.qui # Também é possível passar especificamente o arquivo que você quer compilar

./run.sh
```

Para escolher o arquivo a ser analisado e ativar ou desativar as opções de visualização, é necessário editar diretamente o código de `src/quinas/Main.java`, alterando a variável `arquivo` e as flags booleanas para `true` ou `false`:

```java
String arquivo = "teste/teste.qui";
boolean mostrarDisplay = false;
boolean mostrarAst = false;
boolean mostrarTabela = true;
```

Opções disponíveis em `src/quinas/Main.java` (também podem ser passadas via linha de comando com `--tabela`, `--ast`, `--display` e `-o <saida.c>`):

- `arquivo`: caminho do arquivo `.qui` a ser analisado (padrão: `"teste/teste.qui"`);
- `mostrarTabela`: quando `true`, exibe a tabela de símbolos por escopo e as coerções implícitas (`inteiro -> real`) detectadas (padrão: `true`);
- `mostrarAst`: quando `true`, imprime a árvore sintática abstrata no terminal (`ASTPrinter`) (padrão: `false`);
- `mostrarDisplay`: quando `true`, abre a janela gráfica da árvore sintática abstrata (`ASTDisplay`) (padrão: `false`).

Após alterar o arquivo ou as flags em `src/quinas/Main.java`, execute novamente `./run.sh` (que recompila e executa o projeto).
