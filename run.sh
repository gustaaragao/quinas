#!/bin/bash
set -e

# Garante que o script seja executado a partir do diretório raiz do projeto
cd "$(dirname "$0")"

# Compila o projeto
# ./build.sh

# Determina os caminhos dos arquivos de entrada (.qui) e saída (.c e .o)
ARQUIVO="teste/teste.qui"
ARQUIVO_SAIDA=""
MOSTRAR_DISPLAY=false
PROXIMO_E_SAIDA=false

for arg in "$@"; do
  if [ "$PROXIMO_E_SAIDA" = true ]; then
    ARQUIVO_SAIDA="$arg"
    PROXIMO_E_SAIDA=false
    continue
  fi
  case "$arg" in
    --display)
      MOSTRAR_DISPLAY=true
      ;;
    --ast|--tabela)
      ;;
    -o)
      PROXIMO_E_SAIDA=true
      ;;
    *)
      ARQUIVO="$arg"
      ;;
  esac
done

if [ -n "$ARQUIVO_SAIDA" ]; then
  ARQUIVO_C="$ARQUIVO_SAIDA"
else
  case "$ARQUIVO" in
    *.qui) ARQUIVO_C="${ARQUIVO%.qui}.c" ;;
    *) ARQUIVO_C="${ARQUIVO}.c" ;;
  esac
fi

case "$ARQUIVO_C" in
  *.c) ARQUIVO_O="${ARQUIVO_C%.c}.o" ;;
  *) ARQUIVO_O="${ARQUIVO_C}.o" ;;
esac

MTIME_ANTES=""
if [ "$MOSTRAR_DISPLAY" = true ] && [ -f "$ARQUIVO_C" ]; then
  MTIME_ANTES="$(stat -c '%Y.%y' "$ARQUIVO_C" 2>/dev/null || true)"
fi

# Executa o compilador repassando quaisquer argumentos fornecidos (gera o .c)
java -Dfile.encoding=UTF-8 -cp target quinas.Main "$@"

# Se --display foi usado e houve erro semântico, o .c não foi gerado/atualizado
if [ "$MOSTRAR_DISPLAY" = true ]; then
  if [ ! -f "$ARQUIVO_C" ]; then
    exit 0
  fi
  MTIME_DEPOIS="$(stat -c '%Y.%y' "$ARQUIVO_C" 2>/dev/null || true)"
  if [ -n "$MTIME_ANTES" ] && [ "$MTIME_ANTES" = "$MTIME_DEPOIS" ]; then
    exit 0
  fi
fi

# Compila o código C gerado em .o na mesma pasta
if ! command -v gcc >/dev/null 2>&1; then
  printf '\033[31mErro: gcc não encontrado no PATH para gerar %s.\033[0m\n' "$ARQUIVO_O" >&2
  exit 1
fi

gcc "$ARQUIVO_C" -o "$ARQUIVO_O" -lm
printf '\033[32mExecutável gerado em: %s\033[0m\n' "$ARQUIVO_O"
