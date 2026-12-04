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
bool q_TemDivisor(ld q_dividendo, ld q_limitesuperior, ld q_limiteinferior);
bool q_Primo(ld q_nu);
bool q_Main(void);

// Definições das funções
bool q_TemDivisor(ld q_dividendo, ld q_limitesuperior, ld q_limiteinferior) {
    return ((q__gt((q_limiteinferior), (q_limitesuperior))) ? (false) : ((((q__eq((q__resto((q_dividendo), (q_limitesuperior))), (0.0L))) || (q__eq((q__resto((q_dividendo), (q_limiteinferior))), (0.0L))))) ? (true) : (q_TemDivisor(q_dividendo, ((q_limitesuperior) - (1.0L)), ((q_limiteinferior) + (1.0L))))));
}

bool q_Primo(ld q_nu) {
    return ((((q__eq((q_nu), (1.0L))) || (q__eq((q_nu), (0.0L))))) ? (false) : ((!(q_TemDivisor(q_nu, ((q_nu) - (1.0L)), 2.0L)))));
}

bool q_Main(void) {
    return q_Primo(7.0L);
}

int main(void) {
    bool _resultado = q_Main();
    printf("%s\n", _resultado ? "V" : "F");
    return 0;
}
