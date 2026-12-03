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
ld q_And(ld q_aa, ld q_bb, ld q_qtdbits);
ld q_Not(ld q_aa, ld q_qtdbits);
ld q_Or(ld q_aa, ld q_bb, ld q_qtdbits);
ld q_Xor(ld q_aa, ld q_bb, ld q_qtdbits);
ld q_Main(void);

// Definições das funções
ld q_And(ld q_aa, ld q_bb, ld q_qtdbits) {
    return ({
        const bool _init_0 = q__eq((q__resto((q_aa), (2.0L))), (1.0L));
        const bool q_XX = _init_0;
        const bool _init_1 = q__eq((q__resto((q_bb), (2.0L))), (1.0L));
        const bool q_YY = _init_1;
        ((q__eq((q_qtdbits), (0.0L))) ? (0.0L) : ((((q_XX) && (q_YY))) ? (((1.0L) + (((2.0L) * (q_And(q__div_int((q_aa), (2.0L)), q__div_int((q_bb), (2.0L)), ((q_qtdbits) - (1.0L)))))))) : (((2.0L) * (q_And(q__div_int((q_aa), (2.0L)), q__div_int((q_bb), (2.0L)), ((q_qtdbits) - (1.0L))))))));
    });
}

ld q_Not(ld q_aa, ld q_qtdbits) {
    return ({
        const bool _init_2 = q__eq((q__resto((q_aa), (2.0L))), (1.0L));
        const bool q_XX = _init_2;
        ((q__eq((q_qtdbits), (0.0L))) ? (0.0L) : (((!(q_XX))) ? (((1.0L) + (((2.0L) * (q_Not(q__div_int((q_aa), (2.0L)), ((q_qtdbits) - (1.0L)))))))) : (((2.0L) * (q_Not(q__div_int((q_aa), (2.0L)), ((q_qtdbits) - (1.0L))))))));
    });
}

ld q_Or(ld q_aa, ld q_bb, ld q_qtdbits) {
    return ({
        const bool _init_3 = q__eq((q__resto((q_aa), (2.0L))), (1.0L));
        const bool q_XX = _init_3;
        const bool _init_4 = q__eq((q__resto((q_bb), (2.0L))), (1.0L));
        const bool q_YY = _init_4;
        ((q__eq((q_qtdbits), (0.0L))) ? (0.0L) : ((((q_XX) || (q_YY))) ? (((1.0L) + (((2.0L) * (q_Or(q__div_int((q_aa), (2.0L)), q__div_int((q_bb), (2.0L)), ((q_qtdbits) - (1.0L)))))))) : (((2.0L) * (q_Or(q__div_int((q_aa), (2.0L)), q__div_int((q_bb), (2.0L)), ((q_qtdbits) - (1.0L))))))));
    });
}

ld q_Xor(ld q_aa, ld q_bb, ld q_qtdbits) {
    return ({
        const bool _init_5 = q__eq((q__resto((q_aa), (2.0L))), (1.0L));
        const bool q_XX = _init_5;
        const bool _init_6 = q__eq((q__resto((q_bb), (2.0L))), (1.0L));
        const bool q_YY = _init_6;
        ((q__eq((q_qtdbits), (0.0L))) ? (0.0L) : ((q__eq((q_XX), (q_YY))) ? (((2.0L) * (q_Xor(q__div_int((q_aa), (2.0L)), q__div_int((q_bb), (2.0L)), ((q_qtdbits) - (1.0L)))))) : (((1.0L) + (((2.0L) * (q_Xor(q__div_int((q_aa), (2.0L)), q__div_int((q_bb), (2.0L)), ((q_qtdbits) - (1.0L))))))))));
    });
}

ld q_Main(void) {
    return ((((q_Or(12.0L, 10.0L, 4.0L)) - (((q_And(12.0L, 10.0L, 4.0L)) + (q_Xor(12.0L, 10.0L, 4.0L)))))) + (((((q_Not(12.0L, 4.0L)) + (12.0L))) - (15.0L))));
}

int main(void) {
    ld _resultado = q_Main();
    printf("%.15Lf\n", _resultado);
    return 0;
}
