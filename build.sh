#!/bin/bash
set -e

# Garante que o script seja executado a partir do diretório raiz do projeto
cd "$(dirname "$0")"

# Define variables for paths
PACKAGE="quinas"
SRC_DIR="src"
TARGET_DIR="target"
LEXER_DAT="$PACKAGE/lexer/lexer.dat"
PARSER_DAT="$PACKAGE/parser/parser.dat"

# Cleanup previous builds.
rm -rf ${SRC_DIR}/${PACKAGE}/{analysis,lexer,node,parser} ${TARGET_DIR}

# Build target.
java -jar lib/sablecc.jar ${SRC_DIR}/*.sable
mkdir -p ${TARGET_DIR}
javac $(find ${SRC_DIR} -name '*.java') -d ${TARGET_DIR}

# Copy dat files if they exist
if [ -f "${SRC_DIR}/${LEXER_DAT}" ]; then
  mkdir -p "${TARGET_DIR}/${PACKAGE}/lexer"
  cp "${SRC_DIR}/${LEXER_DAT}" "${TARGET_DIR}/${LEXER_DAT}"
fi

if [ -f "${SRC_DIR}/${PARSER_DAT}" ]; then
  mkdir -p "${TARGET_DIR}/${PACKAGE}/parser"
  cp "${SRC_DIR}/${PARSER_DAT}" "${TARGET_DIR}/${PARSER_DAT}"
fi