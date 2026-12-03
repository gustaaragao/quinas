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
bool q_TemDivisor(ld q_dividendo, ld q_limitesuperior, ld q_limiteinferior);
bool q_Primo(ld q_nu);
bool q_Main(void);

// Definições das funções
bool q_TemDivisor(ld q_dividendo, ld q_limitesuperior, ld q_limiteinferior) {
    return ((((q_limiteinferior) > (q_limitesuperior))) ? (false) : ((((((q__resto((q_dividendo), (q_limitesuperior))) == (0.0L))) || (((q__resto((q_dividendo), (q_limiteinferior))) == (0.0L))))) ? (true) : (q_TemDivisor(q_dividendo, ((q_limitesuperior) - (1.0L)), ((q_limiteinferior) + (1.0L))))));
}

bool q_Primo(ld q_nu) {
    return ((((((q_nu) == (1.0L))) || (((q_nu) == (0.0L))))) ? (false) : ((!(q_TemDivisor(q_nu, ((q_nu) - (1.0L)), 2.0L)))));
}

bool q_Main(void) {
    return q_Primo(123.0L);
}

int main(void) {
    bool _resultado = q_Main();
    printf("%s\n", _resultado ? "V" : "F");
    return 0;
}
