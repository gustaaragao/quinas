#include <stdio.h>
#include <stdlib.h>
#include <stdbool.h>
#include <math.h>

// Macros para tipos primitivos do C
typedef long long ll;
typedef long double ld;

// Funções matemáticas predefinidas de Quinas
static inline ld q_Seno(ld x) { return sinl(x); }
static inline ld q_Cosseno(ld x) { return cosl(x); }
static inline ld q_Tangente(ld x) { return tanl(x); }
static inline ld q_Logaritmo(ld x) { return log10l(x); }

// Funções auxiliares internas de runtime
static inline ld q__div_int(ld a, ld b) {
    ld ta = truncl(a);
    ld tb = truncl(b);
    if (tb == 0.0L) {
        volatile ll num = 1, zero = 0;
        return (ld)(num / zero);
    }
    if (ta > -9223372036854775808.0L && ta < 9223372036854775808.0L
            && tb > -9223372036854775808.0L && tb < 9223372036854775808.0L) {
        return (ld)((ll)ta / (ll)tb);
    }
    return truncl(ta / tb);
}
static inline ld q__resto(ld a, ld b) {
    ld ta = truncl(a);
    ld tb = truncl(b);
    if (tb == 0.0L) {
        volatile ll num = 1, zero = 0;
        return (ld)(num % zero);
    }
    if (ta > -9223372036854775808.0L && ta < 9223372036854775808.0L
            && tb > -9223372036854775808.0L && tb < 9223372036854775808.0L) {
        return (ld)((ll)ta % (ll)tb);
    }
    return fmodl(ta, tb);
}
static inline ld q__ler_numero(const char *nome) {
    char buf[128];
    printf("%s = ", nome);
    if (scanf("%127s", buf) != 1) return 0.0L;
    if (buf[0] == '0' && (buf[1] == 'b' || buf[1] == 'B')) {
        ld acc = 0.0L;
        for (int i = 2; buf[i] == '0' || buf[i] == '1'; i++) {
            acc = acc * 2.0L + (ld)(buf[i] - '0');
        }
        return acc;
    }
    for (int i = 0; buf[i] != '\0'; i++) {
        if (buf[i] == ',') buf[i] = '.';
    }
    return strtold(buf, NULL);
}
static inline bool q__ler_booleano(const char *nome) {
    char buf[32];
    printf("%s = ", nome);
    if (scanf("%31s", buf) != 1) return false;
    return (buf[0] == 'V' || buf[0] == 'v' || buf[0] == '1'
            || buf[0] == 'T' || buf[0] == 't');
}

// Cabeçalhos das funções
ld q_ValorAbsoluto(ld q_xx);
ld q_MinhaFuncao(ld q_xx);
ld q_Bissecao(ld (*q_Funcao)(ld), ld q_aa, ld q_bb, ld q_tol, ld q_maxiter);
ld q_Main(void);

// Definições das funções
ld q_ValorAbsoluto(ld q_xx) {
    return ((((q_xx) < (0.0L))) ? ((((-(1.0L))) * (q_xx))) : (q_xx));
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
        ((((q_FP) == (0.0L))) ? (q_PP) : ((((q_OFFSET) < (q_tol))) ? (q_PP) : ((((q_maxiter) == (0.0L))) ? (q_PP) : ((((((q_FA) * (q_FP))) > (0.0L))) ? (q_Bissecao(q_Funcao, q_PP, q_bb, q_tol, ((q_maxiter) - (1.0L)))) : (q_Bissecao(q_Funcao, q_aa, q_PP, q_tol, ((q_maxiter) - (1.0L))))))));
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
