# Quinas
Compilador da linguagem Quinas

## Pré-requisitos

Para compilar e executar o projeto, é necessário ter instalado:

- Java, com os comandos `java` e `javac` disponíveis no `PATH`;
- Bash;
- o arquivo `lib/sablecc.jar`, usado para gerar o lexer e o parser.

## Build

O script `build.sh` gera os analisadores a partir de `src/quinas.sable` e compila o Java:

```bash
./build.sh
```
## Execução

O script `run.sh` recompila o projeto e executa a classe principal `quinas.Main`:

```bash
./run.sh
```

Todos os argumentos passados para `run.sh` são repassados ao compilador. Por exemplo:

```bash
./run.sh codigos/programa1.qui
```

Por padrão, caso não seja passado um argumento ele executa o código presente em `teste/teste.qui`.