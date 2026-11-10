#!/bin/bash
set -euo pipefail

# Garante que o script seja executado a partir do diretório raiz do projeto
cd "$(dirname "$0")"

# Define variables for paths
PACKAGE="quinas"
SRC_DIR="src"
TARGET_DIR="target"
GRAMMAR_FILE="$SRC_DIR/quinas.sable"
LEXER_DAT="$PACKAGE/lexer/lexer.dat"
PARSER_DAT="$PACKAGE/parser/parser.dat"

if [ ! -f lib/sablecc.jar ]; then
  echo "Arquivo lib/sablecc.jar não encontrado." >&2
  exit 1
fi

# Remove apenas as pastas geradas pelo SableCC e o resultado da compilação.
rm -rf "$SRC_DIR/$PACKAGE/analysis" "$SRC_DIR/$PACKAGE/lexer" \
  "$SRC_DIR/$PACKAGE/node" "$SRC_DIR/$PACKAGE/parser" "$TARGET_DIR"

# Build target.
java -Dfile.encoding=UTF-8 -jar lib/sablecc.jar "$GRAMMAR_FILE"
mkdir -p "$TARGET_DIR"
# Normaliza os espaços finais emitidos nas tabelas Java do SableCC.
sed 's/[[:blank:]]*$//' "$SRC_DIR/$PACKAGE/parser/Parser.java" > "$TARGET_DIR/Parser.java.tmp"
mv "$TARGET_DIR/Parser.java.tmp" "$SRC_DIR/$PACKAGE/parser/Parser.java"
JAVA_SOURCES=()
while IFS= read -r -d '' JAVA_SOURCE; do
  JAVA_SOURCES+=("$JAVA_SOURCE")
done < <(find "$SRC_DIR" -name '*.java' -print0)
javac -encoding UTF-8 -d "$TARGET_DIR" "${JAVA_SOURCES[@]}"

# Copy dat files if they exist
if [ -f "${SRC_DIR}/${LEXER_DAT}" ]; then
  mkdir -p "${TARGET_DIR}/${PACKAGE}/lexer"
  cp "${SRC_DIR}/${LEXER_DAT}" "${TARGET_DIR}/${LEXER_DAT}"
fi

if [ -f "${SRC_DIR}/${PARSER_DAT}" ]; then
  mkdir -p "${TARGET_DIR}/${PACKAGE}/parser"
  cp "${SRC_DIR}/${PARSER_DAT}" "${TARGET_DIR}/${PARSER_DAT}"
fi
