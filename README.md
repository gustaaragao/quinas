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

O script `run.sh` recompila o projeto e executa a classe principal `quinas.Main`:

```bash
./run.sh codigos/programa1.qui
```

Opções disponíveis:

- `--tabela`: exibe a tabela de símbolos por escopo e as coerções implícitas (`inteiro -> real`) detectadas;
- `--ast`: imprime a árvore sintática abstrata no terminal (`ASTPrinter`);
- `--display`: abre a janela gráfica da árvore sintática abstrata (`ASTDisplay`).

Exemplos:

```bash
./run.sh --tabela teste/semantico/01_valido_completo.qui
./run.sh --display codigos/programa1.qui
```

Por padrão, caso nenhum arquivo seja informado, é analisado `teste/teste.qui`.
