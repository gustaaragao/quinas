#!/usr/bin/env python3
"""
Suíte de testes de borda e estresse para a Etapa 5 (Análise Semântica e Tabela de Símbolos)
e Etapa 6 (Geração de Código C, compilação GCC e execução) do compilador Quinas.

Uso:
    python3 testes_estresse/rodar_testes.py
"""

from __future__ import annotations

import math
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
from dataclasses import dataclass, field
from pathlib import Path
from typing import Callable, Optional

ROOT = Path(__file__).resolve().parent.parent
CASOS_DIR = ROOT / "testes_estresse" / "casos"
TARGET_DIR = ROOT / "target"

ANSI_RE = re.compile(r"\x1b\[[0-9;]*m")


def strip_ansi(text: str) -> str:
    return ANSI_RE.sub("", text)


def idx_to_letters(n: int, width: int = 3, upper: bool = False) -> str:
    chars = []
    for _ in range(width):
        chars.append(chr(ord("A" if upper else "a") + (n % 26)))
        n //= 26
    return "".join(reversed(chars))


@dataclass
class TestCase:
    name: str
    category: str  # "etapa5" | "etapa6" | "estresse"
    description: str
    source: str
    # Expectation for quinas.Main:
    # "pass" = semantic OK & C generated
    # "semantic_error" = fails with semantic error (exit != 0, "Erros semânticos encontrados")
    # "lexer_or_parser_error" = fails before semantic
    # "codegen_error" = semantic OK, but GeradorCodigo throws exception
    expect_compile: str = "pass"
    min_errors: int = 1
    expected_error_substrings: list[str] = field(default_factory=list)
    expected_coercions_min: int = 0
    expected_coercions_exact: Optional[int] = None
    expected_tabela_substrings: list[str] = field(default_factory=list)
    # Stage 6 execution expectations (only when expect_compile == "pass")
    run_gcc: bool = True
    expect_gcc_ok: bool = True
    check_gcc_warnings: bool = False
    stdin_data: Optional[str] = None
    expect_runtime_signal: Optional[int] = None  # e.g., -8 (SIGFPE)
    expected_stdout: Optional[str] = None
    expected_number: Optional[float] = None
    number_tol: float = 1e-6
    custom_stdout_check: Optional[Callable[[str], tuple[bool, str]]] = None
    timeout_sec: float = 15.0
    is_probe: bool = False  # marks a probe investigating a suspected edge/bug


@dataclass
class TestResult:
    case: TestCase
    status: str  # "PASS" | "FAIL" | "WARN"
    detail: str
    compile_ms: float = 0.0
    gcc_ms: float = 0.0
    run_ms: float = 0.0
    gcc_warnings: str = ""
    raw_stdout: str = ""
    raw_stderr: str = ""


def build_test_cases() -> list[TestCase]:
    cases: list[TestCase] = []

    # =========================================================================
    # ETAPA 5 — PONTO DE ENTRADA (++), DECLARAÇÕES E ESCOPOS
    # =========================================================================

    cases.append(TestCase(
        name="e5_01_sem_main",
        category="etapa5",
        description="Programa sem função marcada com '++'",
        source="""\
[ numero Soma [ numero aa | numero bb ] : [ aa + bb ] ]
""",
        expect_compile="semantic_error",
        expected_error_substrings=["exatamente uma função marcada com '++'"],
    ))

    cases.append(TestCase(
        name="e5_02_duas_mains",
        category="etapa5",
        description="Duas funções marcadas com '++'",
        source="""\
++ [ numero MainUm [] : [ 1 ] ]
++ [ numero MainDois [] : [ 2 ] ]
""",
        expect_compile="semantic_error",
        expected_error_substrings=["múltiplas funções marcadas com '++'"],
    ))

    cases.append(TestCase(
        name="e5_03_tres_mains",
        category="etapa5",
        description="Três funções marcadas com '++' devem gerar 2 erros de conflito",
        source="""\
++ [ numero MainUm [] : [ 1 ] ]
++ [ numero MainDois [] : [ 2 ] ]
++ [ booleano MainTres [] : [ V ] ]
""",
        expect_compile="semantic_error",
        min_errors=2,
        expected_error_substrings=["MainDois", "MainTres"],
    ))

    cases.append(TestCase(
        name="e5_04_main_nome_maiusculo",
        category="etapa5",
        description="Função main com nome todo em maiúsculas (MAIN)",
        source="""\
++ [ numero MAIN [] : [ 42 ] ]
""",
        expect_compile="pass",
        expected_number=42.0,
    ))

    cases.append(TestCase(
        name="e5_05_main_com_param_funcao_probe",
        category="etapa5",
        description="[SONDA] Main '++' com parâmetro de função (Etapa 5 aceita, Etapa 6 lança UnsupportedOperationException)",
        source="""\
++ [ numero Main [ numero Ff [ numero ] ] : [ Ff [ 10 ] ] ]
""",
        expect_compile="semantic_error",  # idealmente Etapa 5 deveria rejeitar se Etapa 6 não suporta
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e5_06_funcao_duplicada",
        category="etapa5",
        description="Duas funções globais com mesmo nome (misto e maiúsculo)",
        source="""\
[ numero Calc [ numero xx ] : [ xx + 1 ] ]
[ booleano Calc [ booleano bb ] : [ bb ] ]
[ numero FOO [ numero xx ] : [ xx ] ]
[ numero FOO [] : [ 1 ] ]
++ [ numero Main [] : [ Calc [ 1 ] + FOO [ 2 ] ] ]
""",
        expect_compile="semantic_error",
        min_errors=2,
        expected_error_substrings=["função 'Calc' já declarada", "função 'FOO' já declarada"],
    ))

    cases.append(TestCase(
        name="e5_07_redeclarar_predefinidas",
        category="etapa5",
        description="Tentativa de redeclarar todas as 4 funções predefinidas",
        source="""\
[ numero Seno [ numero xx ] : [ xx ] ]
[ numero Cosseno [ numero xx ] : [ xx ] ]
[ numero Tangente [ numero xx ] : [ xx ] ]
[ numero Logaritmo [ numero xx ] : [ xx ] ]
++ [ numero Main [] : [ Seno [ 1 ] ] ]
""",
        expect_compile="semantic_error",
        min_errors=4,
        expected_error_substrings=[
            "função predefinida 'Seno'",
            "função predefinida 'Cosseno'",
            "função predefinida 'Tangente'",
            "função predefinida 'Logaritmo'",
        ],
    ))

    cases.append(TestCase(
        name="e5_08_parametros_duplicados",
        category="etapa5",
        description="Parâmetros comuns e parâmetros de função duplicados na mesma função",
        source="""\
[ numero Teste [ numero xx | booleano xx | numero Op [ numero ] | booleano Op [ booleano ] ] :
    [ 1 ]
]
++ [ numero Main [] : [ 0 ] ]
""",
        expect_compile="semantic_error",
        min_errors=2,
        expected_error_substrings=["parâmetro 'xx' já declarado", "parâmetro de função 'Op' já declarado"],
    ))

    cases.append(TestCase(
        name="e5_09_const_duplicada_mesmo_escopo",
        category="etapa5",
        description="Constante redeclarada no mesmo bloco de escopo",
        source="""\
++ [ numero Main [] :
    [
        [
            [ numero AA [ 1 ] ]
            [ booleano AA [ V ] ]
            AA
        ]
    ]
]
""",
        expect_compile="semantic_error",
        expected_error_substrings=["constante 'AA' já declarada neste escopo"],
    ))

    cases.append(TestCase(
        name="e5_10_const_autoreferencia",
        category="etapa5",
        description="Constante referenciando a si mesma durante inicialização",
        source="""\
++ [ numero Main [] :
    [
        [
            [ numero AA [ AA + 1 ] ]
            AA
        ]
    ]
]
""",
        expect_compile="semantic_error",
        expected_error_substrings=["utilizada antes de ser definida/inicializada"],
    ))

    cases.append(TestCase(
        name="e5_11_const_shadowing_autoref_probe",
        category="etapa5",
        description="[SONDA] Constante interna com mesmo nome da externa usada na própria inicialização",
        source="""\
++ [ numero Main [] :
    [
        [
            [ numero AA [ 10 ] ]
            [
                [ numero AA [ AA + 5 ] ]
                AA
            ]
        ]
    ]
]
""",
        expect_compile="semantic_error",
        expected_error_substrings=["utilizada antes de ser definida/inicializada"],
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e5_12_const_forward_ref",
        category="etapa5",
        description="Constante usando outra constante declarada posteriormente no mesmo bloco",
        source="""\
++ [ numero Main [] :
    [
        [
            [ numero AA [ BB + 1 ] ]
            [ numero BB [ 10 ] ]
            AA
        ]
    ]
]
""",
        expect_compile="semantic_error",
        expected_error_substrings=["constante 'BB' não foi declarada"],
    ))

    cases.append(TestCase(
        name="e5_13_const_vazamento_escopo",
        category="etapa5",
        description="Constante de bloco interno acessada fora do escopo (bloco externo e ramo irmão)",
        source="""\
++ [ numero Main [] :
    [
        [
            [ numero RES [
                [
                    [ numero INTERNA [ 10 ] ]
                    INTERNA
                ]
            ] ]
            RES + INTERNA
        ]
    ]
]
""",
        expect_compile="semantic_error",
        expected_error_substrings=["constante 'INTERNA' não foi declarada"],
    ))

    cases.append(TestCase(
        name="e5_14_const_vazamento_entre_guardas",
        category="etapa5",
        description="Constante declarada no ramo 1 de guarda usada no ramo else",
        source="""\
++ [ numero Main [] :
    [
        [
            || V = [ [ numero SOGRAMO [ 5 ] ] SOGRAMO ]
            || # = SOGRAMO
        ]
    ]
]
""",
        expect_compile="semantic_error",
        expected_error_substrings=["constante 'SOGRAMO' não foi declarada"],
    ))

    cases.append(TestCase(
        name="e5_15_param_nao_declarado_e_outro_escopo",
        category="etapa5",
        description="Parâmetro inexistente e parâmetro pertencente a outra função",
        source="""\
[ numero FuncA [ numero alpha ] : [ alpha ] ]
++ [ numero Main [] : [ alpha + beta ] ]
""",
        expect_compile="semantic_error",
        min_errors=2,
        expected_error_substrings=["'alpha' não foi declarado", "'beta' não foi declarado"],
    ))

    cases.append(TestCase(
        name="e5_16_const_sombreia_funcao_maiuscula_chamada_invalida",
        category="etapa5",
        description="Constante local sombreia função global maiúscula e tenta chamá-la como função",
        source="""\
[ numero FOO [ numero xx ] : [ xx + 1 ] ]
++ [ numero Main [] :
    [
        [
            [ numero FOO [ 10 ] ]
            FOO [ 5 ]
        ]
    ]
]
""",
        expect_compile="semantic_error",
        expected_error_substrings=["'FOO' não é uma função"],
    ))

    cases.append(TestCase(
        name="e5_17_const_init_chamando_funcao_homonima_probe",
        category="etapa5",
        description="[SONDA] Constante FOO inicializada chamando função global FOO[5] (constante inserida antes da init bloqueia a função)",
        source="""\
[ numero FOO [ numero xx ] : [ xx . 2 ] ]
++ [ numero Main [] :
    [
        [
            [ numero FOO [ FOO [ 5 ] ] ]
            FOO
        ]
    ]
]
""",
        expect_compile="pass",  # idealmente poderia resolver FOO[5] para a função global, mas Semantico bloqueia
        expected_number=10.0,
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e5_18_funcao_maiuscula_como_valor_e_const_como_funcao",
        category="etapa5",
        description="Função maiúscula usada como valor sem chamada e constante chamada como função",
        source="""\
[ numero FOO [ numero xx ] : [ xx ] ]
++ [ numero Main [] :
    [
        [
            [ numero BAR [ 10 ] ]
            FOO + BAR [ 1 ]
        ]
    ]
]
""",
        expect_compile="semantic_error",
        min_errors=2,
        expected_error_substrings=[
            "função 'FOO' não pode ser usada diretamente como valor",
            "'BAR' não é uma função",
        ],
    ))

    cases.append(TestCase(
        name="e5_19_shadowing_const_valido_troca_tipo",
        category="etapa5",
        description="Shadowing válido de constante em escopo interno alterando tipo (numero -> booleano -> numero)",
        source="""\
++ [ numero Main [] :
    [
        [
            [ numero AA [ 100 ] ]
            [ numero BB [
                [
                    [ booleano AA [ V ] ]
                    [
                        || AA = 23
                        || # = 0
                    ]
                ]
            ] ]
            AA + BB
        ]
    ]
]
""",
        expect_compile="pass",
        expected_number=123.0,
    ))

    # =========================================================================
    # ETAPA 5 — TIPOS, SUBTIPOS (INTEIRO/REAL), COERÇÕES E POLIMORFISMO
    # =========================================================================

    cases.append(TestCase(
        name="e5_20_retorno_incompativel",
        category="etapa5",
        description="Funções retornando tipo incompatível com a declaração (inclusive via bloco_exp)",
        source="""\
[ numero RetBool [] : [ [ [ numero AA [ 1 ] ] V ] ] ]
++ [ booleano Main [] : [ 42 ] ]
""",
        expect_compile="semantic_error",
        min_errors=2,
        expected_error_substrings=["tipo de retorno incompatível na função 'RetBool'", "tipo de retorno incompatível na função 'Main'"],
    ))

    cases.append(TestCase(
        name="e5_21_const_init_incompativel",
        category="etapa5",
        description="Inicialização de constantes com tipo incompatível",
        source="""\
++ [ numero Main [] :
    [
        [
            [ numero AA [ V ] ]
            [ booleano BB [ 123 ] ]
            AA
        ]
    ]
]
""",
        expect_compile="semantic_error",
        min_errors=2,
        expected_error_substrings=[
            "constante 'AA': esperado 'numero', encontrado 'booleano'",
            "constante 'BB': esperado 'booleano', encontrado 'inteiro'",
        ],
    ))

    cases.append(TestCase(
        name="e5_22_guarda_condicao_e_ramos_invalidos",
        category="etapa5",
        description="Condições não-booleanas e ramos incompatíveis em guarda",
        source="""\
++ [ numero Main [] :
    [
        [
            || 1 = 10
            || 2,5 = V
            || # = 20
        ]
    ]
]
""",
        expect_compile="semantic_error",
        min_errors=3,
        expected_error_substrings=["condição de guarda deve ser do tipo 'booleano'", "ramos da guarda possuem tipos incompatíveis"],
    ))

    cases.append(TestCase(
        name="e5_23_div_inteira_e_resto_com_reais_diretos_e_indiretos",
        category="etapa5",
        description="Operadores // e \\ rejeitando reais literais, /, Seno, constante real, guarda real, menos real e potência real",
        source="""\
++ [ numero Main [] :
    [
        [
            [ numero REALCONST [ 1 + 0,5 ] ]
            [ numero GUARDAREAL [ [ || V = 1 || # = 2,0 ] ] ]
            <5,0 // 2>
            + <5 \\ 2,0>
            + < <5 / 2> // 1 >
            + <Seno [ 1 ] \\ 2>
            + <REALCONST // 1>
            + <GUARDAREAL \\ 2>
            + < <-2,5> // 1 >
            + < <2 ´ 0,5> // 1 >
        ]
    ]
]
""",
        expect_compile="semantic_error",
        min_errors=8,
        expected_error_substrings=["não aceita operando real"],
    ))

    cases.append(TestCase(
        name="e5_24_potencia_expoente_negativo_div_inteira_probe",
        category="etapa5",
        description="[SONDA] <2 ´ -1> // 1: potência com expoente negativo resulta em 0.5 (real), mas Semantico infere 'inteiro'",
        source="""\
++ [ numero Main [] : [ <2 ´ -1> // 1 ] ]
""",
        expect_compile="semantic_error",  # sonda: na prática Semantico aceita como inteiro!
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e5_25_coercoes_implicitas_completas",
        category="etapa5",
        description="Contagem exata de coerções implícitas (inteiro -> real) em +, -, ., /, ´, >>, <<, == e guarda",
        source="""\
++ [ numero Main [] :
    [
        [
            [ numero AA [ 1 + 2,5 ] ]
            [ numero BB [ 3,5 - 1 ] ]
            [ numero CC [ 2 . 1,5 ] ]
            [ numero DD [ 5 / 2 ] ]
            [ numero EE [ 5,0 / 2,0 ] ]
            [ numero FF [ 2 ´ 0,5 ] ]
            [ booleano GG [ <1 >> 0,5> ^ <0,5 << 1> ^ <1 == 1,0> ] ]
            [ numero HH [ [ || GG = 1 || # = 2,5 ] ] ]
            AA + BB + CC + DD + EE + FF + HH
        ]
    ]
]
""",
        expect_compile="pass",
        expected_coercions_exact=9,  # +, -, ., 5/2 (not 5,0/2,0), ´, >>, <<, ==, guarda
        expected_number=1 + 2.5 + 2.5 + 3.0 + 2.5 + 2.5 + math.sqrt(2) + 1.0,
    ))

    cases.append(TestCase(
        name="e5_26_tabela_subtipo_constante_probe",
        category="etapa5",
        description="[SONDA] Verificar se --tabela registra o tipo atualizado ou o declarado ('numero') para constante real",
        source="""\
++ [ numero Main [] :
    [
        [
            [ numero PI [ 3,14 ] ]
            PI
        ]
    ]
]
""",
        expect_compile="pass",
        expected_tabela_substrings=["PI : numero [constante]"],
        expected_number=3.14,
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e5_27_igualdade_polimorfismo_e_erros",
        category="etapa5",
        description="Polimorfismo de '==' rejeita misturar numero e booleano e encadeamento 1 == 2 == 3",
        source="""\
++ [ booleano Main [] :
    [
        <1 == V> ^ <1,5 == F> ^ <1 == 2 == 3>
    ]
]
""",
        expect_compile="semantic_error",
        min_errors=3,
        expected_error_substrings=["operador '==' requer operandos compatíveis"],
    ))

    cases.append(TestCase(
        name="e5_28_relacionais_e_logicos_e_aritmeticos_erros",
        category="etapa5",
        description="Erros de tipo em relacionais encadeados, operadores lógicos com números e aritméticos com booleanos",
        source="""\
++ [ booleano Main [] :
    [
        <1 << 2 << 3>
        ^ <3 >> 2 >> 1>
        ^ <V >> 1>
        ^ <1 ^ V>
        ^ <V v 2>
        ^ <¬1>
        ^ < <V + 1> == 2 >
        ^ < -V == 1 >
        ^ <¬2 ´ 2>
        ^ < <2 ´ ¬V> == 1 >
    ]
]
""",
        expect_compile="semantic_error",
        min_errors=10,
    ))

    cases.append(TestCase(
        name="e5_29_alta_ordem_erros_completos",
        category="etapa5",
        description="Todos os erros de assinatura, aridade e passagem em funções de alta ordem",
        source="""\
[ numero Dobro [ numero xx ] : [ xx . 2 ] ]
[ numero SOMA [ numero aa | numero bb ] : [ aa + bb ] ]
[ booleano EhPos [ numero xx ] : [ xx >> 0 ] ]
[ numero Aplica [ numero Ff [ numero ] | numero xx ] : [ Ff [ xx ] ] ]
[ numero Meta [ numero Gg [ numero Hh [ numero ] | numero ] | numero xx ] : [ Gg [ Dobro | xx ] ] ]

++ [ numero Main [] :
    [
        [
            [ numero CONST [ 5 ] ]
            Aplica [ EhPos | 1 ]
            + Aplica [ SOMA | 1 ]
            + Aplica [ CONST | 1 ]
            + Aplica [ NaoExiste | 1 ]
            + Aplica [ NAOEXISTE | 1 ]
            + Dobro [ Dobro ]
            + Dobro [ SOMA ]
            + Dobro [ 1 | 2 | zz ]
            + Dobro []
            + Meta [ Dobro | 1 ]
            + FuncInexistente [ OutraInexistente | 1 ]
        ]
    ]
]
""",
        expect_compile="semantic_error",
        min_errors=13,
        expected_error_substrings=[
            "assinatura incompatível",
            "não foi declarada",
            "número incorreto de argumentos",
            "'zz' não foi declarado",
        ],
    ))

    cases.append(TestCase(
        name="e5_30_alta_ordem_repassar_param_func",
        category="etapa5",
        description="Repassar parâmetro de função (misto e maiúsculo) para outra função de alta ordem (válido e com assinatura incompatível)",
        source="""\
[ numero Aplica [ numero Ff [ numero ] | numero xx ] : [ Ff [ xx ] ] ]
[ numero RepassaOk [ numero OP [ numero ] | numero xx ] : [ Aplica [ OP | xx ] ] ]
[ numero RepassaErro [ booleano BAD [ numero ] | numero xx ] : [ Aplica [ BAD | xx ] ] ]
++ [ numero Main [] : [ 0 ] ]
""",
        expect_compile="semantic_error",
        min_errors=1,
        expected_error_substrings=["assinatura incompatível", "BAD"],
    ))

    cases.append(TestCase(
        name="e5_31_guarda_todos_ramos_com_erro",
        category="etapa5",
        description="Guarda onde todos os ramos têm erro (não deve gerar NPE ou erro em cascata no retorno)",
        source="""\
++ [ numero Main [] :
    [
        [
            || V = xx
            || F = yy
            || # = zz
        ]
    ]
]
""",
        expect_compile="semantic_error",
        min_errors=3,
        expected_error_substrings=["'xx' não foi declarado", "'yy' não foi declarado", "'zz' não foi declarado"],
    ))

    # =========================================================================
    # ETAPA 6 — CASOS DE BORDA DE GERAÇÃO DE CÓDIGO, GCC E EXECUÇÃO
    # =========================================================================

    cases.append(TestCase(
        name="e6_01_precedencia_e_associatividade",
        category="etapa6",
        description="Precedência e associatividade de todos os operadores (-2´2, <-2>´2, 2´3´2, 2´-3, - -5, ¬¬V, == encadeado)",
        source="""\
++ [ booleano Main [] :
    [
        <-2 ´ 2 == -4>
        ^ < < <-2> ´ 2 > == 4 >
        ^ < <2 ´ 3 ´ 2> == 64 >
        ^ < <2 ´ -3> == 0,125 >
        ^ < <10 - 3 - 2> == 5 >
        ^ < <20 // 3 // 2> == 3 >
        ^ < <2 + 3 . 4> == 14 >
        ^ < - -5 == 5 >
        ^ <¬¬V == V>
        ^ < <¬V ^ F> == F >
        ^ < ¬<V ^ F> == V >
        ^ < <F ^ F v V> == V >
        ^ < <V == F == F> == V >
        ^ < <1 == 2 == F> == V >
    ]
]
""",
        expect_compile="pass",
        check_gcc_warnings=True,
        expected_stdout="V",
    ))

    cases.append(TestCase(
        name="e6_02_divisao_negativos_e_resto",
        category="etapa6",
        description="Divisão inteira, resto e divisão real com operandos negativos",
        source="""\
++ [ booleano Main [] :
    [
        < <-7 // 2> == -3 >
        ^ < <7 // -2> == -3 >
        ^ < <-7 // -2> == 3 >
        ^ < <-7 \\ 2> == -1 >
        ^ < <7 \\ -2> == 1 >
        ^ < <-7 \\ -2> == -1 >
        ^ < <-7 / 2> == -3,5 >
    ]
]
""",
        expect_compile="pass",
        expected_stdout="V",
    ))

    cases.append(TestCase(
        name="e6_03_binarios_limites_53bits",
        category="etapa6",
        description="Literais binários extremos: 0b0, 0b1, zeros à esquerda, 32 bits e 53 bits",
        source="""\
++ [ booleano Main [] :
    [
        <0b0 == 0>
        ^ <0b1 == 1>
        ^ <0b00000000 == 0>
        ^ <0b00001010 == 10>
        ^ <0b11111111111111111111111111111111 == 4294967295>
        ^ <0b11111111111111111111111111111111111111111111111111111 == 9007199254740991>
    ]
]
""",
        expect_compile="pass",
        expected_stdout="V",
    ))

    cases.append(TestCase(
        name="e6_04_binario_64bits_overflow_probe",
        category="etapa6",
        description="[SONDA BUG] Literal binário de 64 bits causa NumberFormatException em Long.parseLong(s, 2)",
        source="""\
++ [ numero Main [] : [ 0b1000000000000000000000000000000000000000000000000000000000000000 ] ]
""",
        expect_compile="pass",
        expected_number=float(2**63),
        number_tol=1e5,
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e6_05_precisao_long_double_literais_probe",
        category="etapa6",
        description="[SONDA BUG] Literais sem sufixo 'L' perdem precisão além de 2^53 (9007199254740993 - 9007199254740992 deveria ser 1 em long double)",
        source="""\
++ [ numero Main [] : [ 9007199254740993 - 9007199254740992 ] ]
""",
        expect_compile="pass",
        expected_number=1.0,
        number_tol=1e-9,
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e6_06_precisao_pow_double_vs_long_double_probe",
        category="etapa6",
        description="[SONDA BUG] pow() usa double em vez de powl(): < <2 ´ 60> + 1 > - <2 ´ 60> deveria ser 1 em long double, mas pow retorna double",
        source="""\
++ [ numero Main [] : [ < <2 ´ 60> + 1 > - <2 ´ 60> ] ]
""",
        expect_compile="pass",
        expected_number=1.0,
        number_tol=1e-9,
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e6_07_literal_acima_double_max_probe",
        category="etapa6",
        description="[SONDA BUG] Literal 1e310 (cabe em long double ~1e4932, mas sem sufixo 'L' vira inf -> inf/inf = NaN != 1)",
        source=f"""\
++ [ booleano Main [] : [ < 1{"0" * 310} / 1{"0" * 310} > == 1 ] ]
""",
        expect_compile="pass",
        check_gcc_warnings=True,
        expected_stdout="V",
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e6_08_predefinidas_diretas_e_alta_ordem",
        category="etapa6",
        description="Funções predefinidas (Seno, Cosseno, Tangente, Logaritmo) chamadas diretamente e passadas como argumento de alta ordem",
        source="""\
[ numero Aplica [ numero Ff [ numero ] | numero xx ] : [ Ff [ xx ] ] ]

++ [ numero Main [] :
    [
        Aplica [ Seno | 0 ]
        + Aplica [ Cosseno | 0 ]
        + Aplica [ Tangente | 0 ]
        + Aplica [ Logaritmo | 1000 ]
        + Seno [ 0 ]
        + Cosseno [ 0 ]
        + Logaritmo [ 100 ]
    ]
]
""",
        expect_compile="pass",
        check_gcc_warnings=True,
        expected_number=7.0,  # 0 + 1 + 0 + 3 + 0 + 1 + 2 = 7
    ))

    cases.append(TestCase(
        name="e6_09_alta_ordem_3a_e_4a_ordem_e_zero_args",
        category="etapa6",
        description="Alta ordem: 0 params, nome todo maiúsculo, 3ª ordem, 4ª ordem, retorno booleano e shadowing de Seno/própria função",
        source="""\
[ numero QUARENTA [] : [ 40 ] ]
[ numero DOBRO [ numero xx ] : [ xx . 2 ] ]
[ booleano EhPar [ numero xx ] : [ xx \\ 2 == 0 ] ]

[ numero ChamaZero [ numero Zz [] ] : [ Zz [] ] ]

[ numero Aplica [ numero OP [ numero ] | numero xx ] : [ OP [ xx ] ] ]

[ numero OrdemTres [ numero Gg [ numero Hh [ numero ] | numero ] | numero Ff [ numero ] | numero xx ] :
    [ Gg [ Ff | xx ] ]
]

[ numero OrdemQuatro [
    numero Mm [ numero Gg [ numero Hh [ numero ] | numero ] | numero Ff [ numero ] | numero ]
    | numero Gg [ numero Hh [ numero ] | numero ]
    | numero Ff [ numero ]
    | numero xx
] :
    [ Mm [ Gg | Ff | xx ] ]
]

[ numero Filtra [ booleano Pred [ numero ] | numero xx ] :
    [
        [
            || Pred [ xx ] = xx
            || # = 0
        ]
    ]
]

[ numero SombreiaSeno [ numero Seno [ numero ] | numero xx ] : [ Seno [ xx ] ] ]

[ numero Rec [ numero Rec [ numero ] | numero xx ] : [ Rec [ xx ] ] ]

++ [ numero Main [] :
    [
        ChamaZero [ QUARENTA ]
        + Aplica [ DOBRO | 5 ]
        + OrdemTres [ Aplica | DOBRO | 3 ]
        + OrdemQuatro [ OrdemTres | Aplica | DOBRO | 4 ]
        + Filtra [ EhPar | 8 ]
        + Filtra [ EhPar | 7 ]
        + SombreiaSeno [ DOBRO | 6 ]
        + Rec [ DOBRO | 9 ]
    ]
]
""",
        expect_compile="pass",
        check_gcc_warnings=True,
        expected_number=40 + 10 + 6 + 8 + 8 + 0 + 12 + 18,  # 102
    ))

    cases.append(TestCase(
        name="e6_10_escopos_aninhados_em_todas_posicoes",
        category="etapa6",
        description="Bloco de escopo dentro de condição de guarda, ramo de guarda, argumento de função e inicializador de constante",
        source="""\
[ numero FOO [ numero xx ] : [ xx . 10 ] ]

[ numero Soma [ numero aa | numero bb ] : [ aa + bb ] ]

++ [ numero Main [] :
    [
        [
            [ numero AA [
                [
                    [ numero XX [ 3 ] ]
                    XX + 2
                ]
            ] ]
            [ numero BB [
                [
                    || [ [ numero TESTE [ AA ] ] TESTE == 5 ] = [ [ numero FOO [ 7 ] ] FOO ]
                    || # = 0
                ]
            ] ]
            Soma [
                [ [ numero AA [ 1 ] ] AA + BB ]
                |
                FOO [ AA ]
            ]
        ]
    ]
]
""",
        expect_compile="pass",
        check_gcc_warnings=True,
        expected_number=(1 + 7) + (5 * 10),  # 58
    ))

    cases.append(TestCase(
        name="e6_11_curto_circuito",
        category="etapa6",
        description="Curto-circuito em guardas, ^ (AND) e v (OR) evitando divisão inteira por zero",
        source="""\
[ numero Seguro [ numero xx ] :
    [
        [
            || <xx == 0> = 42
            || # = 100 // xx
        ]
    ]
]

[ booleano CurtoAnd [ numero xx ] :
    [ <xx >> 0> ^ <100 // xx == 5> ]
]

[ booleano CurtoOr [ numero xx ] :
    [ <xx == 0> v <100 // xx == 5> ]
]

++ [ numero Main [] :
    [
        [
            [ booleano AA [ CurtoAnd [ 0 ] ] ]
            [ booleano BB [ CurtoOr [ 0 ] ] ]
            [
                || <¬AA ^ BB> = Seguro [ 0 ]
                || # = -1
            ]
        ]
    ]
]
""",
        expect_compile="pass",
        check_gcc_warnings=True,
        expected_number=42.0,
    ))

    cases.append(TestCase(
        name="e6_12_colisao_palavras_reservadas_c",
        category="etapa6",
        description="Identificadores que coincidem com palavras reservadas e macros do C (int, return, main, printf, sin, ld, ll, bool, NULL, EOF)",
        source="""\
[ numero Int [ numero int | numero double | numero return | numero const | numero ld | numero ll ] :
    [ int + double + return + const + ld + ll ]
]

[ booleano Return [ booleano bool | booleano true | booleano false | booleano static | booleano void ] :
    [ <bool ^ true> v <false ^ static ^ void> ]
]

[ numero Printf [ numero printf | numero scanf | numero sin | numero cos | numero pow | numero main ] :
    [
        [
            [ numero INT [ printf + scanf ] ]
            [ numero NULL [ sin + cos ] ]
            [ numero EOF [ pow + main ] ]
            INT + NULL + EOF
        ]
    ]
]

++ [ numero Main [ numero resultado | booleano buf ] :
    [
        [
            || Return [ buf | V | F | F | F ] = Int [ resultado | 1 | 2 | 3 | 4 | 5 ] + Printf [ 1 | 1 | 1 | 1 | 1 | 1 ]
            || # = 0
        ]
    ]
]
""",
        expect_compile="pass",
        check_gcc_warnings=True,
        stdin_data="10\nV\n",
        custom_stdout_check=lambda out: (
            abs(float(out.strip().splitlines()[-1].split("=")[-1].strip()) - 31.0) < 1e-6,
            f"stdout={out!r}",
        ),
    ))

    cases.append(TestCase(
        name="e6_13_main_interativa_mista_io",
        category="etapa6",
        description="Main interativa recebendo múltiplos parâmetros (numero e booleano) via stdin e retornando booleano",
        source="""\
++ [ booleano Main [ numero aa | booleano flag | numero bb | booleano neg ] :
    [
        [
            || neg = ¬< <aa + bb == 10,5> ^ flag >
            || # = <aa + bb == 10,5> ^ flag
        ]
    ]
]
""",
        expect_compile="pass",
        stdin_data="3.25\nV\n7.25\nF\n",
        custom_stdout_check=lambda out: (
            out.strip().endswith("V"),
            f"stdout={out!r}",
        ),
    ))

    cases.append(TestCase(
        name="e6_14_main_io_virgula_quinas_probe",
        category="etapa6",
        description="[SONDA IO] Entrada com vírgula no padrão Quinas ('3,5' e '2') quebra scanf('%Lf') na locale C",
        source="""\
++ [ numero Main [ numero aa | numero bb ] : [ aa + bb ] ]
""",
        expect_compile="pass",
        stdin_data="3,5\n2\n",
        custom_stdout_check=lambda out: (
            abs(float(out.strip().splitlines()[-1].split("=")[-1].strip()) - 5.5) < 1e-6,
            f"stdout={out!r} (esperado 5.5)",
        ),
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e6_15_divisao_real_zero_e_neg_zero",
        category="etapa6",
        description="Divisão real por zero (inf) e operações especiais de ponto flutuante",
        source="""\
++ [ numero Main [] : [ 1 / 0 ] ]
""",
        expect_compile="pass",
        custom_stdout_check=lambda out: (
            "inf" in out.strip().lower(),
            f"stdout={out.strip()!r}",
        ),
    ))

    cases.append(TestCase(
        name="e6_16_divisao_inteira_zero_sigfpe",
        category="etapa6",
        description="Divisão inteira por zero em tempo de execução gera SIGFPE",
        source="""\
[ numero Div [ numero aa | numero bb ] : [ aa // bb ] ]
++ [ numero Main [] : [ Div [ 10 | 0 ] ] ]
""",
        expect_compile="pass",
        expect_runtime_signal=-8,  # SIGFPE
    ))

    cases.append(TestCase(
        name="e6_17_param_numero_recebendo_real_em_div_inteira_probe",
        category="etapa6",
        description="[SONDA] Função com parâmetro 'numero' usando '//' chamada com literais reais (7,9 // 2,9 -> trunca para 7 // 2 = 3)",
        source="""\
[ numero DivInt [ numero xx | numero yy ] : [ xx // yy ] ]
++ [ numero Main [] : [ DivInt [ 7,9 | 2,9 ] ] ]
""",
        expect_compile="pass",
        expected_number=3.0,
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e6_18_recursao_mutua_e_forward",
        category="etapa6",
        description="Main no topo do arquivo + recursão mútua Par/Impar declaradas abaixo",
        source="""\
++ [ booleano Main [] : [ Par [ 100 ] ^ Impar [ 99 ] ^ ¬Par [ 77 ] ] ]

[ booleano Par [ numero nn ] :
    [
        [
            || <nn == 0> = V
            || # = Impar [ nn - 1 ]
        ]
    ]
]

[ booleano Impar [ numero nn ] :
    [
        [
            || <nn == 0> = F
            || # = Par [ nn - 1 ]
        ]
    ]
]
""",
        expect_compile="pass",
        check_gcc_warnings=True,
        expected_stdout="V",
    ))

    cases.append(TestCase(
        name="e6_19_comentario_eof_sem_newline",
        category="etapa6",
        description="Comentário de linha no EOF sem quebra de linha + comentários de bloco extremos",
        source="/--/----/--/\n/----/--/\n++ [ numero Main [] : [ 7 + 8 ] ]\n-- comentario sem newline no final",
        expect_compile="pass",
        expected_number=15.0,
    ))

    cases.append(TestCase(
        name="e6_20_precisao_real_20_digitos_probe",
        category="etapa6",
        description="[SONDA BUG] Literal real com 19 dígitos perde precisão por faltar sufixo 'L' (double trunca na 16ª casa)",
        source="""\
++ [ booleano Main [] : [ 3,141592653589793238 >> 3,141592653589793115 ] ]
""",
        expect_compile="pass",
        expected_stdout="V",
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e6_21_zero_negativo",
        category="etapa6",
        description="Impressão de -0 (zero negativo IEEE 754 em long double)",
        source="""\
++ [ numero Main [] : [ -0 ] ]
""",
        expect_compile="pass",
        custom_stdout_check=lambda out: (
            out.strip() in ("-0.000000000000000", "0.000000000000000"),
            f"stdout={out.strip()!r}",
        ),
    ))

    cases.append(TestCase(
        name="e6_22_logaritmo_dominio_invalido",
        category="etapa6",
        description="Logaritmo[0] (-inf) e Logaritmo[-1] (nan) em runtime",
        source="""\
++ [ booleano Main [] : [ <Logaritmo [ 0 ] << -1000000> ^ ¬<Logaritmo [ -1 ] == Logaritmo [ -1 ]> ] ]
""",
        expect_compile="pass",
        expected_stdout="V",
    ))

    cases.append(TestCase(
        name="e6_23_div_inteira_overflow_llong_probe",
        category="etapa6",
        description="[SONDA UB] <2 ´ 64> // 2 excede LLONG_MAX: cast (ll) satura/causa UB em C (deveria ser 2^63 = 9223372036854775808)",
        source="""\
[ numero PowDiv [ numero ex ] : [ <2 ´ ex> // 2 ] ]
++ [ numero Main [] : [ PowDiv [ 64 ] ] ]
""",
        expect_compile="pass",
        expected_number=float(2**63),
        number_tol=1e5,
        is_probe=True,
    ))

    cases.append(TestCase(
        name="e6_24_main_bool_input_variantes_probe",
        category="etapa6",
        description="Leitura de booleanos simples na Main (V, v, 1, F, f, 0)",
        source="""\
++ [ booleano Main [ booleano aa | booleano bb | booleano cc | booleano dd ] :
    [ aa ^ bb ^ cc ^ ¬dd ]
]
""",
        expect_compile="pass",
        stdin_data="V\nv\n1\nF\n",
        custom_stdout_check=lambda out: (
            out.strip().endswith("V"),
            f"stdout={out!r}",
        ),
        is_probe=True,
    ))

    # =========================================================================
    # TESTES DE ESTRESSE (ETAPA 5 + ETAPA 6)
    # =========================================================================

    # Stress 1: 200 funções encadeadas em ordem reversa (forward declarations)
    n_funcs = 200
    func_lines = [f"++ [ numero Main [] : [ Func{idx_to_letters(0)} [ 0 ] ] ]"]
    for i in range(n_funcs - 1):
        cur = f"Func{idx_to_letters(i)}"
        nxt = f"Func{idx_to_letters(i + 1)}"
        func_lines.append(f"[ numero {cur} [ numero xx ] : [ {nxt} [ xx + 1 ] ] ]")
    func_lines.append(f"[ numero Func{idx_to_letters(n_funcs - 1)} [ numero xx ] : [ xx + 1 ] ]")
    cases.append(TestCase(
        name="stress_01_200_funcoes_encadeadas",
        category="estresse",
        description="200 funções encadeadas com forward declarations (ordem reversa)",
        source="\n".join(func_lines) + "\n",
        expect_compile="pass",
        expected_number=float(n_funcs),
    ))

    # Stress 2: 300 constantes sequenciais no mesmo escopo
    n_consts = 300
    const_lines = ["++ [ numero Main [] : [ ["]
    const_lines.append("    [ numero CAAA [ 1 ] ]")
    for i in range(1, n_consts):
        cur = "C" + idx_to_letters(i, 3, upper=True)
        prev = "C" + idx_to_letters(i - 1, 3, upper=True)
        const_lines.append(f"    [ numero {cur} [ {prev} + 1 ] ]")
    last_c = "C" + idx_to_letters(n_consts - 1, 3, upper=True)
    const_lines.append(f"    {last_c}")
    const_lines.append("] ] ]")
    cases.append(TestCase(
        name="stress_02_300_constantes_mesmo_bloco",
        category="estresse",
        description="300 constantes dependentes sequenciais no mesmo bloco",
        source="\n".join(const_lines) + "\n",
        expect_compile="pass",
        expected_number=float(n_consts),
    ))

    # Stress 3: 60 escopos aninhados com shadowing
    depth_scopes = 60
    parts = ["++ [ numero Main [] : ["]
    for i in range(depth_scopes):
        cname = "S" + idx_to_letters(i, 3, upper=True)
        parts.append(f"[ [ numero {cname} [ 1 ] ] [ numero SHADOW [ {i + 1} ] ]")
    parts.append("SHADOW + " + " + ".join("S" + idx_to_letters(i, 3, upper=True) for i in range(depth_scopes)))
    parts.append("]" * depth_scopes)
    parts.append("] ]")
    cases.append(TestCase(
        name="stress_03_60_escopos_aninhados",
        category="estresse",
        description="60 blocos de escopo aninhados com shadowing de SHADOW + acesso a todos os 60 níveis",
        source="\n".join(parts) + "\n",
        expect_compile="pass",
        expected_number=float(depth_scopes + depth_scopes),  # 60 + 60 = 120
    ))

    # Stress 4: Guarda com 150 ramos
    n_branches = 150
    guard_lines = ["[ numero Classifica [ numero xx ] : [ ["]
    for i in range(n_branches):
        guard_lines.append(f"    || <xx == {i}> = {i * 3 + 1}")
    guard_lines.append("    || # = -1")
    guard_lines.append("] ] ]")
    guard_lines.append(f"++ [ numero Main [] : [ Classifica [ 0 ] + Classifica [ 75 ] + Classifica [ {n_branches - 1} ] + Classifica [ 999 ] ] ]")
    expected_guard = (0 * 3 + 1) + (75 * 3 + 1) + ((n_branches - 1) * 3 + 1) + (-1)
    cases.append(TestCase(
        name="stress_04_guarda_150_ramos",
        category="estresse",
        description="Guarda com 150 ramos condicionais (ternários encadeados de 150 níveis)",
        source="\n".join(guard_lines) + "\n",
        expect_compile="pass",
        expected_number=float(expected_guard),
    ))

    # Stress 5: Expressão com 150 níveis de parênteses e 400 somas
    depth_par = 150
    sum_terms = " + ".join(["1"] * 400)
    deep_expr = "< " * depth_par + sum_terms + " >" * depth_par
    cases.append(TestCase(
        name="stress_05_expressao_profunda",
        category="estresse",
        description="Expressão com 150 parênteses aninhados e 400 operadores de soma encadeados",
        source=f"++ [ numero Main [] : [ {deep_expr} ] ]\n",
        expect_compile="pass",
        expected_number=400.0,
    ))

    # Stress 6: Função com 25 parâmetros mistos (numero, booleano, alta ordem)
    p_decls = []
    p_uses = []
    call_args = []
    expected_arity = 0
    for i in range(20):
        pname = "p" + idx_to_letters(i, 3)
        p_decls.append(f"numero {pname}")
        p_uses.append(pname)
        call_args.append(str(i + 1))
        expected_arity += (i + 1)
    for i in range(3):
        bname = "b" + idx_to_letters(i, 3)
        p_decls.append(f"booleano {bname}")
        call_args.append("V")
    p_decls.append("numero Ff [ numero ]")
    p_decls.append("numero Gg [ numero ]")
    call_args.append("Dobro")
    call_args.append("Triplo")
    expected_arity += (2 * 10) + (3 * 10)
    stress6_src = f"""\
[ numero Dobro [ numero xx ] : [ xx . 2 ] ]
[ numero Triplo [ numero xx ] : [ xx . 3 ] ]
[ numero MuitosParams [ {" | ".join(p_decls)} ] :
    [
        [
            || <baaa ^ baab ^ baac> = {" + ".join(p_uses)} + Ff [ 10 ] + Gg [ 10 ]
            || # = 0
        ]
    ]
]
++ [ numero Main [] : [ MuitosParams [ {" | ".join(call_args)} ] ] ]
"""
    cases.append(TestCase(
        name="stress_06_funcao_25_parametros",
        category="estresse",
        description="Função com 25 parâmetros mistos (20 numero, 3 booleano, 2 funções de alta ordem)",
        source=stress6_src,
        expect_compile="pass",
        expected_number=float(expected_arity),
    ))

    # Stress 7: Recursão pesada em runtime (Ackermann + Fibonacci + Recursão mútua 10.000)
    cases.append(TestCase(
        name="stress_07_recursao_pesada_runtime",
        category="estresse",
        description="Recursão pesada: Ackermann(3, 7)=1021, Fib(26)=121393, Par(10000)=V",
        source="""\
[ numero Ack [ numero mm | numero nn ] :
    [
        [
            || <mm == 0> = nn + 1
            || <nn == 0> = Ack [ mm - 1 | 1 ]
            || # = Ack [ mm - 1 | Ack [ mm | nn - 1 ] ]
        ]
    ]
]

[ numero Fib [ numero nn ] :
    [
        [
            || <nn << 2> = nn
            || # = Fib [ nn - 1 ] + Fib [ nn - 2 ]
        ]
    ]
]

[ booleano Par [ numero nn ] :
    [
        [
            || <nn == 0> = V
            || # = Impar [ nn - 1 ]
        ]
    ]
]

[ booleano Impar [ numero nn ] :
    [
        [
            || <nn == 0> = F
            || # = Par [ nn - 1 ]
        ]
    ]
]

++ [ numero Main [] :
    [
        [
            || Par [ 10000 ] = Ack [ 3 | 7 ] + Fib [ 26 ]
            || # = -1
        ]
    ]
]
""",
        expect_compile="pass",
        expected_number=1021.0 + 121393.0,
    ))

    # Stress 8: Integração numérica (Riemann) com alta ordem + Seno (5.000 passos recursivos)
    cases.append(TestCase(
        name="stress_08_integracao_numerica_alta_ordem",
        category="estresse",
        description="Integração numérica de Seno(x) em [0, pi] com 5000 passos recursivos passando Seno por alta ordem (~2.0)",
        source="""\
[ numero SomaRiemann [ numero Ff [ numero ] | numero aa | numero hh | numero passos ] :
    [
        [
            || <passos == 0> = 0
            || # = <Ff [ aa ] . hh> + SomaRiemann [ Ff | aa + hh | hh | passos - 1 ]
        ]
    ]
]

++ [ numero Main [] :
    [
        [
            [ numero PI [ 3,141592653589793 ] ]
            [ numero PASSOS [ 5000 ] ]
            [ numero PASSO [ PI / PASSOS ] ]
            SomaRiemann [ Seno | 0 | PASSO | PASSOS ]
        ]
    ]
]
""",
        expect_compile="pass",
        expected_number=2.0,
        number_tol=1e-4,
    ))

    # Stress 9: Identificadores muito longos (200 caracteres)
    long_func = "F" + "a" * 199
    long_param = "p" * 200
    long_const = "C" * 200
    cases.append(TestCase(
        name="stress_09_identificadores_200_chars",
        category="estresse",
        description="Identificadores de função, parâmetro e constante com 200 letras cada",
        source=f"""\
[ numero {long_func} [ numero {long_param} ] :
    [
        [
            [ numero {long_const} [ {long_param} + 7 ] ]
            {long_const} . 2
        ]
    ]
]
++ [ numero Main [] : [ {long_func} [ 14 ] ] ]
""",
        expect_compile="pass",
        check_gcc_warnings=True,
        expected_number=42.0,
    ))

    # Stress 10: 200 erros semânticos simultâneos (recuperação de erros da Etapa 5)
    err_lines = ["++ [ numero Main [] : [ ["]
    for i in range(50):
        cname = "E" + idx_to_letters(i, 3, upper=True)
        err_lines.append(f"    [ numero {cname} [ V ] ]")  # 50 init incompatível
    for i in range(50):
        cname = "R" + idx_to_letters(i, 3, upper=True)
        err_lines.append(f"    [ numero {cname} [ 1,5 // 2 ] ]")  # 50 // com real
    for i in range(50):
        cname = "U" + idx_to_letters(i, 3, upper=True)
        missing = "M" + idx_to_letters(i, 3, upper=True)
        err_lines.append(f"    [ numero {cname} [ {missing} ] ]")  # 50 constante não declarada
    for i in range(50):
        cname = "B" + idx_to_letters(i, 3, upper=True)
        err_lines.append(f"    [ booleano {cname} [ 1 + V ] ]")  # 50 erro em + e tipo
    err_lines.append("    1")
    err_lines.append("] ] ]")
    cases.append(TestCase(
        name="stress_10_200_erros_semanticos_simultaneos",
        category="estresse",
        description="200+ erros semânticos simultâneos em um único arquivo (recuperação sem crash)",
        source="\n".join(err_lines) + "\n",
        expect_compile="semantic_error",
        min_errors=200,
    ))

    # Stress 11: Árvore binária balanceada de expressões (512 folhas = 511 operadores)
    def build_tree(n: int) -> str:
        if n == 1:
            return "1"
        half = n // 2
        return f"< {build_tree(half)} + {build_tree(n - half)} >"

    cases.append(TestCase(
        name="stress_11_arvore_expressoes_512_folhas",
        category="estresse",
        description="Árvore binária balanceada de expressões com 512 folhas (511 operadores + 511 pares de < >)",
        source=f"++ [ numero Main [] : [ {build_tree(512)} ] ]\n",
        expect_compile="pass",
        expected_number=512.0,
    ))

    # Stress 12: Cadeia desbalanceada de 1500 somas (profundidade de AST = 1500)
    chain_1500 = " + ".join(["1"] * 1500)
    cases.append(TestCase(
        name="stress_12_cadeia_1500_somas_profundidade_ast",
        category="estresse",
        description="Cadeia linear de 1500 somas (AST com profundidade 1500: testa pilha de recursão do Semantico, GeradorCodigo e GCC)",
        source=f"++ [ numero Main [] : [ {chain_1500} ] ]\n",
        expect_compile="pass",
        expected_number=1500.0,
    ))

    return cases


def run_single_test(case: TestCase, tmpdir: Path) -> TestResult:
    # Salva arquivo .qui na pasta organizada
    qui_dir = CASOS_DIR / case.category
    qui_dir.mkdir(parents=True, exist_ok=True)
    qui_path = qui_dir / f"{case.name}.qui"
    qui_path.write_text(case.source, encoding="utf-8")

    out_c = tmpdir / f"{case.name}.c"
    out_bin = tmpdir / f"{case.name}.o"

    # 1. Executa compilador Quinas (Etapas 2-6)
    cmd = ["java", "-Dfile.encoding=UTF-8", "-cp", str(TARGET_DIR), "quinas.Main", "--tabela", "-o", str(out_c), str(qui_path)]
    t0 = time.perf_counter()
    try:
        proc = subprocess.run(cmd, capture_output=True, text=True, timeout=case.timeout_sec, cwd=str(ROOT))
    except subprocess.TimeoutExpired:
        return TestResult(case, "FAIL", f"TIMEOUT na compilação Quinas (> {case.timeout_sec}s)")
    compile_ms = (time.perf_counter() - t0) * 1000.0

    stdout = strip_ansi(proc.stdout)
    stderr = strip_ansi(proc.stderr)

    # Verifica expectativa da compilação Quinas
    if case.expect_compile == "semantic_error":
        if proc.returncode == 0:
            return TestResult(
                case,
                "FAIL",
                "Esperava erro semântico, mas compilou com sucesso!",
                compile_ms=compile_ms,
                raw_stdout=stdout,
                raw_stderr=stderr,
            )
        if out_c.exists():
            return TestResult(
                case,
                "FAIL",
                "Erro semântico reportado, MAS arquivo .c foi gerado indevidamente!",
                compile_ms=compile_ms,
                raw_stdout=stdout,
                raw_stderr=stderr,
            )
        m = re.search(r"Erros semânticos encontrados \((\d+)\):", stderr)
        if not m:
            return TestResult(
                case,
                "FAIL",
                f"Falhou, mas não com erro semântico esperado. stderr={stderr.strip()[:250]}",
                compile_ms=compile_ms,
                raw_stdout=stdout,
                raw_stderr=stderr,
            )
        err_count = int(m.group(1))
        if err_count < case.min_errors:
            return TestResult(
                case,
                "FAIL",
                f"Esperava >= {case.min_errors} erros semânticos, encontrou {err_count}.",
                compile_ms=compile_ms,
                raw_stdout=stdout,
                raw_stderr=stderr,
            )
        missing = [sub for sub in case.expected_error_substrings if sub not in stderr]
        if missing:
            return TestResult(
                case,
                "FAIL",
                f"Mensagens de erro esperadas não encontradas: {missing}",
                compile_ms=compile_ms,
                raw_stdout=stdout,
                raw_stderr=stderr,
            )
        return TestResult(
            case,
            "PASS",
            f"Rejeitado corretamente com {err_count} erro(s) semântico(s)",
            compile_ms=compile_ms,
            raw_stdout=stdout,
            raw_stderr=stderr,
        )

    # Caso expect_compile == "pass"
    if proc.returncode != 0:
        return TestResult(
            case,
            "FAIL",
            f"Compilação Quinas falhou (rc={proc.returncode}): {stderr.strip()[:250]}",
            compile_ms=compile_ms,
            raw_stdout=stdout,
            raw_stderr=stderr,
        )
    if not out_c.exists():
        return TestResult(
            case,
            "FAIL",
            "Compilação retornou 0, mas arquivo .c não foi criado!",
            compile_ms=compile_ms,
            raw_stdout=stdout,
            raw_stderr=stderr,
        )

    # Verifica coerções registradas no --tabela
    coercions = re.findall(r"Coerção implícita \(inteiro -> real\):", stdout)
    if case.expected_coercions_exact is not None and len(coercions) != case.expected_coercions_exact:
        return TestResult(
            case,
            "FAIL",
            f"Esperava exatamente {case.expected_coercions_exact} coerções, encontrou {len(coercions)}.",
            compile_ms=compile_ms,
            raw_stdout=stdout,
            raw_stderr=stderr,
        )
    if len(coercions) < case.expected_coercions_min:
        return TestResult(
            case,
            "FAIL",
            f"Esperava >= {case.expected_coercions_min} coerções, encontrou {len(coercions)}.",
            compile_ms=compile_ms,
            raw_stdout=stdout,
            raw_stderr=stderr,
        )

    missing_tab = [sub for sub in case.expected_tabela_substrings if sub not in stdout]
    if missing_tab:
        return TestResult(
            case,
            "FAIL",
            f"Substrings esperadas na tabela não encontradas: {missing_tab}",
            compile_ms=compile_ms,
            raw_stdout=stdout,
            raw_stderr=stderr,
        )

    if not case.run_gcc:
        return TestResult(case, "PASS", "Etapa 5 OK e C gerado", compile_ms=compile_ms)

    # 2. Compila com GCC (Etapa 6)
    gcc_cmd = ["gcc", str(out_c), "-o", str(out_bin), "-lm"]
    if case.check_gcc_warnings:
        gcc_cmd = ["gcc", "-Wall", "-Wextra", str(out_c), "-o", str(out_bin), "-lm"]

    t1 = time.perf_counter()
    try:
        gcc_proc = subprocess.run(gcc_cmd, capture_output=True, text=True, timeout=case.timeout_sec)
    except subprocess.TimeoutExpired:
        return TestResult(case, "FAIL", f"TIMEOUT na compilação GCC (> {case.timeout_sec}s)", compile_ms=compile_ms)
    gcc_ms = (time.perf_counter() - t1) * 1000.0

    gcc_warn = gcc_proc.stderr.strip()
    if gcc_proc.returncode != 0:
        if not case.expect_gcc_ok:
            return TestResult(case, "PASS", "GCC falhou como esperado", compile_ms=compile_ms, gcc_ms=gcc_ms)
        return TestResult(
            case,
            "FAIL",
            f"GCC falhou (rc={gcc_proc.returncode}): {gcc_warn[:300]}",
            compile_ms=compile_ms,
            gcc_ms=gcc_ms,
            gcc_warnings=gcc_warn,
        )

    # 3. Executa o binário gerado (Etapa 6)
    t2 = time.perf_counter()
    try:
        run_proc = subprocess.run(
            [str(out_bin)],
            input=case.stdin_data,
            capture_output=True,
            text=True,
            timeout=case.timeout_sec,
        )
    except subprocess.TimeoutExpired:
        return TestResult(
            case,
            "FAIL",
            f"TIMEOUT na execução do binário (> {case.timeout_sec}s)",
            compile_ms=compile_ms,
            gcc_ms=gcc_ms,
        )
    run_ms = (time.perf_counter() - t2) * 1000.0

    if case.expect_runtime_signal is not None:
        if run_proc.returncode == case.expect_runtime_signal:
            return TestResult(
                case,
                "PASS",
                f"Sinal de runtime esperado recebido (rc={run_proc.returncode})",
                compile_ms=compile_ms,
                gcc_ms=gcc_ms,
                run_ms=run_ms,
            )
        return TestResult(
            case,
            "FAIL",
            f"Esperava sinal {case.expect_runtime_signal}, recebeu rc={run_proc.returncode}, out={run_proc.stdout!r}",
            compile_ms=compile_ms,
            gcc_ms=gcc_ms,
            run_ms=run_ms,
        )

    if run_proc.returncode != 0:
        return TestResult(
            case,
            "FAIL",
            f"Executável terminou com erro (rc={run_proc.returncode}), stdout={run_proc.stdout!r}, stderr={run_proc.stderr!r}",
            compile_ms=compile_ms,
            gcc_ms=gcc_ms,
            run_ms=run_ms,
        )

    out_text = run_proc.stdout.strip()

    if case.custom_stdout_check is not None:
        ok, msg = case.custom_stdout_check(run_proc.stdout)
        status = "PASS" if ok else "FAIL"
        return TestResult(
            case, status, msg, compile_ms=compile_ms, gcc_ms=gcc_ms, run_ms=run_ms, gcc_warnings=gcc_warn
        )

    if case.expected_stdout is not None:
        if out_text != case.expected_stdout:
            return TestResult(
                case,
                "FAIL",
                f"Saída esperada={case.expected_stdout!r}, obtida={out_text!r}",
                compile_ms=compile_ms,
                gcc_ms=gcc_ms,
                run_ms=run_ms,
                gcc_warnings=gcc_warn,
            )
        return TestResult(
            case,
            "PASS",
            f"Saída={out_text}",
            compile_ms=compile_ms,
            gcc_ms=gcc_ms,
            run_ms=run_ms,
            gcc_warnings=gcc_warn,
        )

    if case.expected_number is not None:
        try:
            got = float(out_text)
        except ValueError:
            return TestResult(
                case,
                "FAIL",
                f"Não foi possível converter saída para número: {out_text!r}",
                compile_ms=compile_ms,
                gcc_ms=gcc_ms,
                run_ms=run_ms,
                gcc_warnings=gcc_warn,
            )
        if not math.isclose(got, case.expected_number, rel_tol=0.0, abs_tol=case.number_tol):
            return TestResult(
                case,
                "FAIL",
                f"Esperado={case.expected_number}, obtido={out_text} (diff={abs(got - case.expected_number):.3g})",
                compile_ms=compile_ms,
                gcc_ms=gcc_ms,
                run_ms=run_ms,
                gcc_warnings=gcc_warn,
            )
        return TestResult(
            case,
            "PASS",
            f"Resultado={out_text}",
            compile_ms=compile_ms,
            gcc_ms=gcc_ms,
            run_ms=run_ms,
            gcc_warnings=gcc_warn,
        )

    return TestResult(
        case, "PASS", f"Executou OK (stdout={out_text!r})", compile_ms=compile_ms, gcc_ms=gcc_ms, run_ms=run_ms, gcc_warnings=gcc_warn
    )


def main() -> int:
    if not TARGET_DIR.exists():
        print("Erro: diretório 'target' não encontrado. Execute ./build.sh primeiro.", file=sys.stderr)
        return 2

    cases = build_test_cases()
    results: list[TestResult] = []

    with tempfile.TemporaryDirectory(prefix="quinas_testes_") as tmp:
        tmpdir = Path(tmp)
        for cat_label, cat_key in [
            ("ETAPA 5 — ANÁLISE SEMÂNTICA E TABELA DE SÍMBOLOS", "etapa5"),
            ("ETAPA 6 — GERAÇÃO DE CÓDIGO C, GCC E EXECUÇÃO", "etapa6"),
            ("TESTES DE ESTRESSE (ETAPAS 5 E 6)", "estresse"),
        ]:
            print("=" * 88)
            print(cat_label)
            print("=" * 88)
            for case in [c for c in cases if c.category == cat_key]:
                res = run_single_test(case, tmpdir)
                results.append(res)
                tag = "[PASS]" if res.status == "PASS" else ("[SONDA-FAIL]" if case.is_probe else "[FAIL]")
                timing = f"quinas={res.compile_ms:.0f}ms"
                if res.gcc_ms > 0:
                    timing += f", gcc={res.gcc_ms:.0f}ms"
                if res.run_ms > 0:
                    timing += f", run={res.run_ms:.0f}ms"
                print(f"{tag:12} {case.name:48} ({timing})")
                print(f"             {case.description}")
                print(f"             -> {res.detail}")
                if res.gcc_warnings:
                    first_warn = res.gcc_warnings.splitlines()[0]
                    print(f"             [GCC WARN] {first_warn}")

    total = len(results)
    passed = sum(1 for r in results if r.status == "PASS")
    probe_fails = [r for r in results if r.status != "PASS" and r.case.is_probe]
    hard_fails = [r for r in results if r.status != "PASS" and not r.case.is_probe]
    with_warnings = [r for r in results if r.gcc_warnings]

    print("\n" + "=" * 88)
    print(f"RESUMO: {passed}/{total} passaram | {len(hard_fails)} falhas diretas | {len(probe_fails)} sondas de bug/borda dispararam | {len(with_warnings)} com warnings GCC")
    print("=" * 88)
    if hard_fails:
        print("\nFalhas diretas:")
        for r in hard_fails:
            print(f"  - {r.case.name}: {r.detail}")
    if probe_fails:
        print("\nSondas de bug/borda que dispararam (comportamentos a investigar/corrigir):")
        for r in probe_fails:
            print(f"  - {r.case.name}: {r.detail}")
    if with_warnings:
        print("\nCasos com warnings do GCC (-Wall -Wextra):")
        for r in with_warnings:
            print(f"  - {r.case.name}:")
            for line in r.gcc_warnings.splitlines()[:6]:
                print(f"      {line}")

    return 0 if not hard_fails else 1


if __name__ == "__main__":
    sys.exit(main())
