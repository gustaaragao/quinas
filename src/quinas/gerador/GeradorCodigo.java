package quinas.gerador;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import quinas.analysis.DepthFirstAdapter;
import quinas.node.*;

// Gerador de Código Alvo em C
public class GeradorCodigo extends DepthFirstAdapter {

    private final StringBuilder codigo = new StringBuilder();
    private ADecFuncaoDecFuncao funcaoMain;
    private int nivelIndent = 1;
    private int contadorTemp = 0;

    private String indentacao() {
        return "    ".repeat(nivelIndent);
    }

    private void emitir(String formato, Object... args) {
        codigo.append(String.format(Locale.ROOT, formato, args));
    }

    private void emitirChamadaBinaria(String funcC, PExp left, PExp right) {
        codigo.append(funcC).append("((");
        left.apply(this);
        codigo.append("), (");
        right.apply(this);
        codigo.append("))");
    }

    private void emitirBinario(PExp left, String operadorC, PExp right) {
        codigo.append("((");
        left.apply(this);
        codigo.append(") ").append(operadorC).append(" (");
        right.apply(this);
        codigo.append("))");
    }

    public String getCodigo() {
        return codigo.toString();
    }

    public Path salvarArquivo(Path destino) throws IOException {
        Path pai = destino.getParent();
        if (pai != null) {
            Files.createDirectories(pai);
        }
        Files.writeString(destino, getCodigo(), StandardCharsets.UTF_8);
        return destino;
    }

    // Programa
    @Override
    public void caseAProgramaPrograma(AProgramaPrograma node) {
        // Cabeçalho do programa C
        codigo.append("#include <stdio.h>\n");
        codigo.append("#include <stdlib.h>\n");
        codigo.append("#include <stdbool.h>\n");
        codigo.append("#include <math.h>\n");

        // Macros
        codigo.append("// Macros para tipos primitivos do C\n");
        codigo.append("typedef long long ll;\n");
        codigo.append("typedef long double ld;\n");

        // Constantes
        codigo.append("// Constantes\n");
        codigo.append("const ld EPS = 1e-15;\n");

        // Funções Predefinidas de Seno, Cosseno, Tangente e Log
        codigo.append("// Funções matemáticas predefinidas de Quinas\n");
        codigo.append("static inline ld q_Seno(ld x) { return sinl(x); }\n");
        codigo.append("static inline ld q_Cosseno(ld x) { return cosl(x); }\n");
        codigo.append("static inline ld q_Tangente(ld x) { return tanl(x); }\n");
        codigo.append("static inline ld q_Logaritmo(ld x) { return log10l(x); }\n");

        // Funções auxiliar de Leitura
        codigo.append("// Funções auxiliares de Leitura\n");
        // 1. Ler um número
        codigo.append("static inline ld q__ler_numero(const char *nome) { ");
        codigo.append("printf(\"%s (inteiro) = \", nome); ld valor; scanf(\"%Lf\", &valor); return valor; }\n");
        // 2. Ler um booleano
        codigo.append("static inline bool q__ler_booleano(const char *nome) { ");
        codigo.append("printf(\"%s (booleano) = \", nome); int valor; scanf(\"%d\", &valor); return (valor != 0); }\n");

        // Funções para facilitar a operações
        codigo.append("// Funções para facilitar a operações\n");
        codigo.append("// 1. Divisão Inteira e Resto\n");
        codigo.append("static inline ld q__div_int(ld a, ld b) { return truncl(truncl(a) / truncl(b)); }\n");
        codigo.append("static inline ld q__resto(ld a, ld b) { return fmodl(truncl(a), truncl(b)); }\n");
        codigo.append("// 2. Comparação\n");
        codigo.append("static inline bool q__eq(ld a, ld b) { return fabsl(a - b) <= EPS; }\n");
        codigo.append("static inline bool q__gt(ld a, ld b) { return (a - b) > EPS; }\n");
        codigo.append("static inline bool q__lt(ld a, ld b) { return (b - a) > EPS; }\n\n");

        List<ADecFuncaoDecFuncao> funcoes = new ArrayList<>();
        for (PDecFuncao dec : node.getDecFuncao()) {
            ADecFuncaoDecFuncao func = (ADecFuncaoDecFuncao) dec;
            funcoes.add(func);
            if (func.getModificadorFuncMain() != null) {
                this.funcaoMain = func;
            }
        }

        // Passo 1: Cabeçalhos das Funções
        codigo.append("// Cabeçalhos das funções\n");
        for (ADecFuncaoDecFuncao func : funcoes) {
            emitir("%s;\n", gerarCabecalhoFuncao(func));
        }
        codigo.append("\n");

        // Passo 2: Definições das funções
        codigo.append("// Definições das funções\n");
        for (ADecFuncaoDecFuncao func : funcoes) {
            func.apply(this);
        }

        // Passo 3: Main do C
        gerarMainC();
    }

    // Declaração de funções
    @Override
    public void caseADecFuncaoDecFuncao(ADecFuncaoDecFuncao node) {
        emitir("%s {\n    return ", gerarCabecalhoFuncao(node));
        node.getExp().apply(this);
        codigo.append(";\n}\n\n");
    }

    private String gerarCabecalhoFuncao(ADecFuncaoDecFuncao node) {
        String tipoRetorno = Utils.converterTipo(node.getTipo());
        String nomeFunc = Utils.identificador(Utils.extrairNomeFuncao(node.getNomeFuncao()));

        List<PParam> params = node.getParam();
        if (params.isEmpty()) {
            return String.format("%s %s(void)", tipoRetorno, nomeFunc);
        }

        List<String> paramsC = new ArrayList<>();
        for (PParam p : params) {
            paramsC.add(gerarParametro(p));
        }
        return String.format("%s %s(%s)", tipoRetorno, nomeFunc, String.join(", ", paramsC));
    }

    private String gerarParametro(PParam param) {
        if (param instanceof AParamComumParam) {
            AParamComumParam comum = (AParamComumParam) param;
            String tipo = Utils.converterTipo(comum.getTipo());
            String nome = Utils.identificador(comum.getIdParametro().getText());
            return tipo + " " + nome;
        }
        if (param instanceof AParamFuncParam) {
            AAssFuncAssinatura ass = (AAssFuncAssinatura) ((AParamFuncParam) param).getAssinatura();
            return Utils.gerarAssinatura(ass, true);
        }
        throw new IllegalStateException("Tipo inesperado de PParam: " + param);
    }

    // Operadores aritméticos
    @Override
    public void caseASomaExp(ASomaExp node) { // SOMA
        emitirBinario(node.getLeft(), "+", node.getRight());
    }

    @Override
    public void caseASubExp(ASubExp node) { // SUBTRAÇÃO
        emitirBinario(node.getLeft(), "-", node.getRight());
    }

    @Override
    public void caseAMultExp(AMultExp node) { // MULTIPLICAÇÃO
        emitirBinario(node.getLeft(), "*", node.getRight());
    }

    @Override
    public void caseADivisaoRealExp(ADivisaoRealExp node) { // DIVISÃO REAL
        // x = ((ld) (a) / (ld) (b))
        codigo.append("((ld)(");
        node.getLeft().apply(this);
        codigo.append(") / (ld)(");
        node.getRight().apply(this);
        codigo.append("))");
    }

    @Override
    public void caseADivisaoInteiraExp(ADivisaoInteiraExp node) { // DIVISÃO INTEIRA
        codigo.append("q__div_int((");
        node.getLeft().apply(this);
        codigo.append("), (");
        node.getRight().apply(this);
        codigo.append("))");
    }

    @Override
    public void caseARestoExp(ARestoExp node) { // RESTO
        codigo.append("q__resto((");
        node.getLeft().apply(this);
        codigo.append("), (");
        node.getRight().apply(this);
        codigo.append("))");
    }

    @Override
    public void caseAPotenciacaoExp(APotenciacaoExp node) { // POTENCIAÇÃO
        codigo.append("powl((");
        node.getLeft().apply(this);
        codigo.append("), (");
        node.getRight().apply(this);
        codigo.append("))");
    }

    @Override
    public void caseAMenosExp(AMenosExp node) {
        codigo.append("(-(");
        node.getExp().apply(this);
        codigo.append("))");
    }

    // Operadores relacionais e booleanos
    @Override
    public void caseAMaiorQueExp(AMaiorQueExp node) { // MAIOR QUE
        emitirChamadaBinaria("q__gt", node.getLeft(), node.getRight());
    }

    @Override
    public void caseAMenorQueExp(AMenorQueExp node) { // MENOR QUE
        emitirChamadaBinaria("q__lt", node.getLeft(), node.getRight());
    }

    @Override
    public void caseAIgualdadeExp(AIgualdadeExp node) { // IGUAL
        emitirChamadaBinaria("q__eq", node.getLeft(), node.getRight());
    }

    @Override
    public void caseAAndExp(AAndExp node) { // AND
        emitirBinario(node.getLeft(), "&&", node.getRight());
    }

    @Override
    public void caseAOrExp(AOrExp node) { // OR
        emitirBinario(node.getLeft(), "||", node.getRight());
    }

    @Override
    public void caseANotExp(ANotExp node) { // NOT
        codigo.append("(!(");
        node.getExp().apply(this);
        codigo.append("))");
    }

    // Literais
    @Override
    public void caseABoolExp(ABoolExp node) {
        String valor = node.getBool().getText();
        codigo.append(Utils.converterLiteral(valor));
    }

    @Override
    public void caseADecimalExp(ADecimalExp node) {
        String valor = node.getNumeroDecimal().getText();
        codigo.append(Utils.converterLiteral(valor));
    }

    @Override
    public void caseARealExp(ARealExp node) {
        String valor = node.getNumeroReal().getText();
        codigo.append(Utils.converterLiteral(valor));
    }

    @Override
    public void caseABinExp(ABinExp node) {
        String valor = node.getNumeroBinario().getText();
        codigo.append(Utils.converterLiteral(valor));
    }

    // Identificadores
    @Override
    public void caseAIdParamExp(AIdParamExp node) {
        codigo.append(Utils.identificador(node.getIdParametro().getText()));
    }

    @Override
    public void caseAIdConstExp(AIdConstExp node) {
        codigo.append(Utils.identificador(node.getIdConstante().getText()));
    }

    // Guardas, blocos de expressão e chamadas de função
    @Override
    public void caseAIfElseExp(AIfElseExp node) {
        List<PIf> ifs = node.getIfs();
        for (PIf ifNode : ifs) {
            AIfIf ramo = (AIfIf) ifNode;
            codigo.append("((");
            ramo.getLeft().apply(this);
            codigo.append(") ? (");
            ramo.getRight().apply(this);
            codigo.append(") : ");
        }

        codigo.append("(");
        node.getElse().apply(this);
        codigo.append(")");

        for (int i = 0; i < ifs.size(); i++) {
            codigo.append(")");
        }
    }

    @Override
    public void caseAEscopoExp(AEscopoExp node) {
        codigo.append("({\n");
        nivelIndent++;
        String indent = indentacao();

        for (PDecConst decNode : node.getDecConst()) {
            ADecConstDecConst dec = (ADecConstDecConst) decNode;
            String tipo = Utils.converterTipo(dec.getTipo());
            String nome = Utils.identificador(dec.getIdConstante().getText());
            String temp = "_init_" + (contadorTemp++);
            emitir("%sconst %s %s = ", indent, tipo, temp);
            dec.getExp().apply(this);
            emitir(";\n%sconst %s %s = %s;\n", indent, tipo, nome, temp);
        }

        codigo.append(indent);
        node.getExp().apply(this);
        codigo.append(";\n");

        nivelIndent--;
        codigo.append(indentacao()).append("})");
    }

    @Override
    public void caseAChamadaFuncExp(AChamadaFuncExp node) {
        String nomeFunc = Utils.identificador(Utils.extrairNomeFuncao(node.getName()));
        codigo.append(nomeFunc).append("(");

        List<PArg> args = node.getArgs();
        for (int i = 0; i < args.size(); i++) {
            if (i > 0) {
                codigo.append(", ");
            }
            PArg arg = args.get(i);
            if (arg instanceof AExpArg) {
                ((AExpArg) arg).getExp().apply(this);
            } else if (arg instanceof AArgFuncArg) {
                codigo.append(Utils.identificador(((AArgFuncArg) arg).getIdFuncao().getText()));
            } else {
                throw new IllegalStateException("Tipo inesperado de PArg: " + arg);
            }
        }

        codigo.append(")");
    }

    // Função Main em C
    private void gerarMainC() {
        codigo.append("int main(void) {\n");
        if (funcaoMain != null) {
            String nomeMain = Utils.identificador(Utils.extrairNomeFuncao(funcaoMain.getNomeFuncao()));
            List<String> argsChamada = new ArrayList<>();

            for (PParam p : funcaoMain.getParam()) {
                if (p instanceof AParamComumParam) {
                    AParamComumParam comum = (AParamComumParam) p;
                    String nomeOriginal = comum.getIdParametro().getText();
                    String nomeC = Utils.identificador(nomeOriginal);
                    argsChamada.add(nomeC);

                    if (comum.getTipo() instanceof ATipoNumTipo) {
                        emitir("    ld %s = q__ler_numero(\"%s\");\n", nomeC, nomeOriginal);
                    } else if (comum.getTipo() instanceof ATipoBoolTipo) {
                        emitir("    bool %s = q__ler_booleano(\"%s\");\n", nomeC, nomeOriginal);
                    }
                }
            }

            String chamada = String.format("%s(%s)", nomeMain, String.join(", ", argsChamada));
            if (funcaoMain.getTipo() instanceof ATipoNumTipo) {
                emitir("    ld _resultado = %s;\n", chamada);
                emitir("    printf(\"%%.15Lf\\n\", _resultado);\n");
            } else if (funcaoMain.getTipo() instanceof ATipoBoolTipo) {
                emitir("    bool _resultado = %s;\n", chamada);
                emitir("    printf(\"%%s\\n\", _resultado ? \"V\" : \"F\");\n");
            }
        }
        codigo.append("    return 0;\n}\n");
    }
}
