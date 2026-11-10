#!/bin/bash
set -e

# Garante que o script seja executado a partir do diretório raiz do projeto
cd "$(dirname "$0")"

# Compila o projeto (SableCC, Java e copia os arquivos necessários)
./build.sh

# Executa o compilador repassando quaisquer argumentos fornecidos
java -Dfile.encoding=UTF-8 -cp target quinas.Main "$@"
