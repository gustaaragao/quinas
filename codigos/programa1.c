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
bool q_TemDivisor(ld q_dividendo, ld q_limitesuperior, ld q_limiteinferior);
bool q_Primo(ld q_nu);
bool q_Main(void);

// Definições das funções
bool q_TemDivisor(ld q_dividendo, ld q_limitesuperior, ld q_limiteinferior) {
    return ((((q_limiteinferior) > (q_limitesuperior))) ? (false) : ((((((((ld)((ll)(q_dividendo) % (ll)(q_limitesuperior)))) == (0.0))) || (((((ld)((ll)(q_dividendo) % (ll)(q_limiteinferior)))) == (0.0))))) ? (true) : (q_TemDivisor(q_dividendo, ((q_limitesuperior) - (1.0)), ((q_limiteinferior) + (1.0))))));
}

bool q_Primo(ld q_nu) {
    return ((((((q_nu) == (1.0))) || (((q_nu) == (0.0))))) ? (false) : ((!(q_TemDivisor(q_nu, ((q_nu) - (1.0)), 2.0)))));
}

bool q_Main(void) {
    return q_Primo(123.0);
}

int main(void) {
    bool _resultado = q_Main();
    printf("%s\n", _resultado ? "V" : "F");
    return 0;
}
