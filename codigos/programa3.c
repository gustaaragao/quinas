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
ld q_And(ld q_aa, ld q_bb, ld q_qtdbits);
ld q_Not(ld q_aa, ld q_qtdbits);
ld q_Or(ld q_aa, ld q_bb, ld q_qtdbits);
ld q_Xor(ld q_aa, ld q_bb, ld q_qtdbits);
ld q_Main(void);

// Definições das funções
ld q_And(ld q_aa, ld q_bb, ld q_qtdbits) {
    return ({
        const bool q_XX = ((((ld)((ll)(q_aa) % (ll)(2.0)))) == (1.0));
        const bool q_YY = ((((ld)((ll)(q_bb) % (ll)(2.0)))) == (1.0));
        ((((q_qtdbits) == (0.0))) ? (0.0) : ((((q_XX) && (q_YY))) ? (((1.0) + (((2.0) * (q_And(((ld)((ll)(q_aa) / (ll)(2.0))), ((ld)((ll)(q_bb) / (ll)(2.0))), ((q_qtdbits) - (1.0)))))))) : (((2.0) * (q_And(((ld)((ll)(q_aa) / (ll)(2.0))), ((ld)((ll)(q_bb) / (ll)(2.0))), ((q_qtdbits) - (1.0))))))));
    });
}

ld q_Not(ld q_aa, ld q_qtdbits) {
    return ({
        const bool q_XX = ((((ld)((ll)(q_aa) % (ll)(2.0)))) == (1.0));
        ((((q_qtdbits) == (0.0))) ? (0.0) : (((!(q_XX))) ? (((1.0) + (((2.0) * (q_Not(((ld)((ll)(q_aa) / (ll)(2.0))), ((q_qtdbits) - (1.0)))))))) : (((2.0) * (q_Not(((ld)((ll)(q_aa) / (ll)(2.0))), ((q_qtdbits) - (1.0))))))));
    });
}

ld q_Or(ld q_aa, ld q_bb, ld q_qtdbits) {
    return ({
        const bool q_XX = ((((ld)((ll)(q_aa) % (ll)(2.0)))) == (1.0));
        const bool q_YY = ((((ld)((ll)(q_bb) % (ll)(2.0)))) == (1.0));
        ((((q_qtdbits) == (0.0))) ? (0.0) : ((((q_XX) || (q_YY))) ? (((1.0) + (((2.0) * (q_Or(((ld)((ll)(q_aa) / (ll)(2.0))), ((ld)((ll)(q_bb) / (ll)(2.0))), ((q_qtdbits) - (1.0)))))))) : (((2.0) * (q_Or(((ld)((ll)(q_aa) / (ll)(2.0))), ((ld)((ll)(q_bb) / (ll)(2.0))), ((q_qtdbits) - (1.0))))))));
    });
}

ld q_Xor(ld q_aa, ld q_bb, ld q_qtdbits) {
    return ({
        const bool q_XX = ((((ld)((ll)(q_aa) % (ll)(2.0)))) == (1.0));
        const bool q_YY = ((((ld)((ll)(q_bb) % (ll)(2.0)))) == (1.0));
        ((((q_qtdbits) == (0.0))) ? (0.0) : ((((q_XX) == (q_YY))) ? (((2.0) * (q_Xor(((ld)((ll)(q_aa) / (ll)(2.0))), ((ld)((ll)(q_bb) / (ll)(2.0))), ((q_qtdbits) - (1.0)))))) : (((1.0) + (((2.0) * (q_Xor(((ld)((ll)(q_aa) / (ll)(2.0))), ((ld)((ll)(q_bb) / (ll)(2.0))), ((q_qtdbits) - (1.0))))))))));
    });
}

ld q_Main(void) {
    return ((((q_Or(12.0, 10.0, 4.0)) - (((q_And(12.0, 10.0, 4.0)) + (q_Xor(12.0, 10.0, 4.0)))))) + (((((q_Not(12.0, 4.0)) + (12.0))) - (15.0))));
}

int main(void) {
    ld _resultado = q_Main();
    printf("%.15Lf\n", _resultado);
    return 0;
}
