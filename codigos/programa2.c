#include <stdio.h>
#include <stdlib.h>
#include <stdbool.h>
#include <math.h>
// Macros para tipos primitivos do C
typedef long long ll;
typedef long double ld;
// Constantes
const ld EPS = 1e-15;
// Funções matemáticas predefinidas de Quinas
static inline ld q_Seno(ld x) { return sinl(x); }
static inline ld q_Cosseno(ld x) { return cosl(x); }
static inline ld q_Tangente(ld x) { return tanl(x); }
static inline ld q_Logaritmo(ld x) { return log10l(x); }
// Funções auxiliares de Leitura
static inline ld q__ler_numero(const char *nome) { printf("%s (inteiro) = ", nome); ld valor; scanf("%Lf", &valor); return valor; }
static inline bool q__ler_booleano(const char *nome) { printf("%s (booleano) = ", nome); int valor; scanf("%d", &valor); return (valor != 0); }
// Funções para facilitar a operações
// 1. Divisão Inteira e Resto
static inline ld q__div_int(ld a, ld b) { return truncl(truncl(a) / truncl(b)); }
static inline ld q__resto(ld a, ld b) { return fmodl(truncl(a), truncl(b)); }
// 2. Comparação
static inline bool q__eq(ld a, ld b) { return fabsl(a - b) <= EPS; }
static inline bool q__gt(ld a, ld b) { return (a - b) > EPS; }
static inline bool q__lt(ld a, ld b) { return (b - a) > EPS; }

// Cabeçalhos das funções
ld q_ValorAbsoluto(ld q_xx);
ld q_MinhaFuncao(ld q_xx);
ld q_Bissecao(ld (*q_Funcao)(ld), ld q_aa, ld q_bb, ld q_tol, ld q_maxiter);
ld q_Main(void);

// Definições das funções
ld q_ValorAbsoluto(ld q_xx) {
    return ((q__lt((q_xx), (0.0L))) ? ((((-(1.0L))) * (q_xx))) : (q_xx));
}

ld q_MinhaFuncao(ld q_xx) {
    return ({
        const ld _init_0 = q_Seno(q_xx);
        const ld q_VALORSENO = _init_0;
        const ld _init_1 = q_Cosseno(q_xx);
        const ld q_VALORCOSSENO = _init_1;
        const ld _init_2 = q_Tangente(q_xx);
        const ld q_VALORTANGENTE = _init_2;
        const ld _init_3 = q_Logaritmo(q_xx);
        const ld q_VALORLOG = _init_3;
        ((((((q_VALORSENO) * (q_VALORCOSSENO))) * (q_VALORTANGENTE))) - (powl((q_VALORLOG), (2.0L))));
    });
}

ld q_Bissecao(ld (*q_Funcao)(ld), ld q_aa, ld q_bb, ld q_tol, ld q_maxiter) {
    return ({
        const ld _init_4 = ((ld)(q_ValorAbsoluto(((q_bb) - (q_aa)))) / (ld)(2.0L));
        const ld q_OFFSET = _init_4;
        const ld _init_5 = ((q_aa) + (q_OFFSET));
        const ld q_PP = _init_5;
        const ld _init_6 = q_Funcao(q_aa);
        const ld q_FA = _init_6;
        const ld _init_7 = q_Funcao(q_PP);
        const ld q_FP = _init_7;
        ((q__eq((q_FP), (0.0L))) ? (q_PP) : ((q__lt((q_OFFSET), (q_tol))) ? (q_PP) : ((q__eq((q_maxiter), (0.0L))) ? (q_PP) : ((q__gt((((q_FA) * (q_FP))), (0.0L))) ? (q_Bissecao(q_Funcao, q_PP, q_bb, q_tol, ((q_maxiter) - (1.0L)))) : (q_Bissecao(q_Funcao, q_aa, q_PP, q_tol, ((q_maxiter) - (1.0L))))))));
    });
}

ld q_Main(void) {
    return q_Bissecao(q_MinhaFuncao, 1.0L, 5.0L, 0.001L, 10000.0L);
}

int main(void) {
    ld _resultado = q_Main();
    printf("%.15Lf\n", _resultado);
    return 0;
}
