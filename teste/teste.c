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
ld q_Max(ld q_xx, ld q_yy);
ld q_AplicaOperador(ld q_xx, ld q_yy, ld (*q_Op)(ld, ld));
ld q_Principal(ld q_xx, ld q_yy);

// Definições das funções
ld q_Max(ld q_xx, ld q_yy) {
    return ((q__gt((q_xx), (q_yy))) ? (q_xx) : (q_yy));
}

ld q_AplicaOperador(ld q_xx, ld q_yy, ld (*q_Op)(ld, ld)) {
    return q_Op(q_xx, q_yy);
}

ld q_Principal(ld q_xx, ld q_yy) {
    return q_AplicaOperador(q_xx, q_yy, q_Max);
}

int main(void) {
    ld q_xx = q__ler_numero("xx");
    ld q_yy = q__ler_numero("yy");
    ld _resultado = q_Principal(q_xx, q_yy);
    printf("%.15Lf\n", _resultado);
    return 0;
}
