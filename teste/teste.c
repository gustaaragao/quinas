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
ld q_Funcao(ld q_valor);
ld q_Main(void);

// Definições das funções
ld q_Funcao(ld q_valor) {
    return ({
        const bool q_PAR = ((((ld)((ll)(q_valor) % (ll)(2.0)))) == (0.0));
        ((q_PAR) ? (((ld)(q_valor) / (ld)(2.0))) : (((ld)(((q_valor) + (1.0))) / (ld)(2.0))));
    });
}

ld q_Main(void) {
    return q_Funcao(12233445.0);
}

int main(void) {
    ld _resultado = q_Main();
    printf("%.15Lf\n", _resultado);
    return 0;
}
