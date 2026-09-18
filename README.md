# Quinas
Compilador da Linguagem Quina

## Pré-requisitos

Para compilar e executar o projeto, é necessário ter instalado:

- Java, com os comandos `java` e `javac` disponíveis no `PATH`;
- Bash;
- o arquivo `lib/sablecc.jar`, usado para gerar o lexer e o parser.

## Build

O script `build.sh` dbuilda o projeto (SableCC e o Main.java):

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