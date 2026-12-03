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
ld q_Funcao(ld q_valor);
ld q_Main(void);

// Definições das funções
ld q_Funcao(ld q_valor) {
    return ({
        const bool _init_0 = ((q__resto((q_valor), (2.0L))) == (0.0L));
        const bool q_PAR = _init_0;
        ((q_PAR) ? (((ld)(q_valor) / (ld)(2.0L))) : (((ld)(((q_valor) + (1.0L))) / (ld)(2.0L))));
    });
}

ld q_Main(void) {
    return q_Funcao(12233445.0L);
}

int main(void) {
    ld _resultado = q_Main();
    printf("%.15Lf\n", _resultado);
    return 0;
}
