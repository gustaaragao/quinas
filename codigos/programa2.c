#include <stdio.h>
#include <stdbool.h>
#include <math.h>

// Macros para tipos primitivos do C
typedef long long ll;
typedef long double ld;

// Funções matemáticas predefinidas de Quinas
static inline ld q_Seno(ld x) { return (ld) sin(x); }
static inline ld q_Cosseno(ld x) { return (ld) cos(x); }
static inline ld q_Tangente(ld x) { return (ld) tan(x); }
static inline ld q_Logaritmo(ld x) { return (ld) log10(x); }

// Cabeçalhos das funções
ld q_ValorAbsoluto(ld q_xx);
ld q_MinhaFuncao(ld q_xx);
ld q_Bissecao(ld (*q_Funcao)(ld), ld q_aa, ld q_bb, ld q_tol, ld q_maxiter);
ld q_Main(void);

// Definições das funções
ld q_ValorAbsoluto(ld q_xx) {
    return ((((q_xx) < (0.0))) ? ((((-(1.0))) * (q_xx))) : (q_xx));
}

ld q_MinhaFuncao(ld q_xx) {
    return ({
        const ld q_VALORSENO = q_Seno(q_xx);
        const ld q_VALORCOSSENO = q_Cosseno(q_xx);
        const ld q_VALORTANGENTE = q_Tangente(q_xx);
        const ld q_VALORLOG = q_Logaritmo(q_xx);
        ((((((q_VALORSENO) * (q_VALORCOSSENO))) * (q_VALORTANGENTE))) - (pow((q_VALORLOG), (2.0))));
    });
}

ld q_Bissecao(ld (*q_Funcao)(ld), ld q_aa, ld q_bb, ld q_tol, ld q_maxiter) {
    return ({
        const ld q_OFFSET = ((ld)(q_ValorAbsoluto(((q_bb) - (q_aa)))) / (ld)(2.0));
        const ld q_PP = ((q_aa) + (q_OFFSET));
        const ld q_FA = q_Funcao(q_aa);
        const ld q_FP = q_Funcao(q_PP);
        ((((q_FP) == (0.0))) ? (q_PP) : ((((q_OFFSET) < (q_tol))) ? (q_PP) : ((((q_maxiter) == (0.0))) ? (q_PP) : ((((((q_FA) * (q_FP))) > (0.0))) ? (q_Bissecao(q_Funcao, q_PP, q_bb, q_tol, ((q_maxiter) - (1.0)))) : (q_Bissecao(q_Funcao, q_aa, q_PP, q_tol, ((q_maxiter) - (1.0))))))));
    });
}

ld q_Main(void) {
    return q_Bissecao(q_MinhaFuncao, 1.0, 5.0, 0.001, 10000.0);
}

int main(void) {
    ld _resultado = q_Main();
    printf("%.15Lf\n", _resultado);
    return 0;
}
