package quinas.gerador;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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
        codigo.append("#include <math.h>\n\n");

        codigo.append("// Macros para tipos primitivos do C\n");
        codigo.append("typedef long long ll;\n");
        codigo.append("typedef long double ld;\n\n");

        // Funções Predefinidas de Seno, Cosseno, Tangente e Log
        codigo.append("// Funções matemáticas predefinidas de Quinas\n");
        codigo.append("static inline ld q_Seno(ld x) { return sinl(x); }\n");
        codigo.append("static inline ld q_Cosseno(ld x) { return cosl(x); }\n");
        codigo.append("static inline ld q_Tangente(ld x) { return tanl(x); }\n");
        codigo.append("static inline ld q_Logaritmo(ld x) { return log10l(x); }\n\n");

        // Auxiliares de divisão inteira, resto e leitura em console
        codigo.append("// Funções auxiliares internas de runtime\n");
        codigo.append("static inline ld q__div_int(ld a, ld b) {\n");
        codigo.append("    ld ta = truncl(a);\n");
        codigo.append("    ld tb = truncl(b);\n");
        codigo.append("    if (tb == 0.0L) {\n");
        codigo.append("        volatile ll num = 1, zero = 0;\n");
        codigo.append("        return (ld)(num / zero);\n");
        codigo.append("    }\n");
        codigo.append("    if (ta > -9223372036854775808.0L && ta < 9223372036854775808.0L\n");
        codigo.append("            && tb > -9223372036854775808.0L && tb < 9223372036854775808.0L) {\n");
        codigo.append("        return (ld)((ll)ta / (ll)tb);\n");
        codigo.append("    }\n");
        codigo.append("    return truncl(ta / tb);\n");
        codigo.append("}\n");
        codigo.append("static inline ld q__resto(ld a, ld b) {\n");
        codigo.append("    ld ta = truncl(a);\n");
        codigo.append("    ld tb = truncl(b);\n");
        codigo.append("    if (tb == 0.0L) {\n");
        codigo.append("        volatile ll num = 1, zero = 0;\n");
        codigo.append("        return (ld)(num % zero);\n");
        codigo.append("    }\n");
        codigo.append("    if (ta > -9223372036854775808.0L && ta < 9223372036854775808.0L\n");
        codigo.append("            && tb > -9223372036854775808.0L && tb < 9223372036854775808.0L) {\n");
        codigo.append("        return (ld)((ll)ta % (ll)tb);\n");
        codigo.append("    }\n");
        codigo.append("    return fmodl(ta, tb);\n");
        codigo.append("}\n");
        codigo.append("static inline ld q__ler_numero(const char *nome) {\n");
        codigo.append("    char buf[128];\n");
        codigo.append("    printf(\"%s = \", nome);\n");
        codigo.append("    if (scanf(\"%127s\", buf) != 1) return 0.0L;\n");
        codigo.append("    if (buf[0] == '0' && (buf[1] == 'b' || buf[1] == 'B')) {\n");
        codigo.append("        ld acc = 0.0L;\n");
        codigo.append("        for (int i = 2; buf[i] == '0' || buf[i] == '1'; i++) {\n");
        codigo.append("            acc = acc * 2.0L + (ld)(buf[i] - '0');\n");
        codigo.append("        }\n");
        codigo.append("        return acc;\n");
        codigo.append("    }\n");
        codigo.append("    for (int i = 0; buf[i] != '\\0'; i++) {\n");
        codigo.append("        if (buf[i] == ',') buf[i] = '.';\n");
        codigo.append("    }\n");
        codigo.append("    return strtold(buf, NULL);\n");
        codigo.append("}\n");
        codigo.append("static inline bool q__ler_booleano(const char *nome) {\n");
        codigo.append("    char buf[32];\n");
        codigo.append("    printf(\"%s = \", nome);\n");
        codigo.append("    if (scanf(\"%31s\", buf) != 1) return false;\n");
        codigo.append("    return (buf[0] == 'V' || buf[0] == 'v' || buf[0] == '1'\n");
        codigo.append("            || buf[0] == 'T' || buf[0] == 't');\n");
        codigo.append("}\n\n");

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
            codigo.append(gerarCabecalhoFuncao(func)).append(";\n");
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
        codigo.append(gerarCabecalhoFuncao(node)).append(" {\n");
        codigo.append("    return ");
        node.getExp().apply(this);
        codigo.append(";\n");
        codigo.append("}\n\n");
    }

    private String gerarCabecalhoFuncao(ADecFuncaoDecFuncao node) {
        String tipoRetorno = Utils.converterTipo(node.getTipo());
        String nomeFunc = Utils.identificador(Utils.extrairNomeFuncao(node.getNomeFuncao()));

        List<PParam> params = node.getParam();
        if (params.isEmpty()) {
            return tipoRetorno + " " + nomeFunc + "(void)";
        }

        List<String> paramsC = new ArrayList<>();
        for (PParam p : params) {
            paramsC.add(gerarParametro(p));
        }
        return tipoRetorno + " " + nomeFunc + "(" + String.join(", ", paramsC) + ")";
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
        emitirBinario(node.getLeft(), ">", node.getRight());
    }

    @Override
    public void caseAMenorQueExp(AMenorQueExp node) { // MENOR QUE
        emitirBinario(node.getLeft(), "<", node.getRight());
    }

    @Override
    public void caseAIgualdadeExp(AIgualdadeExp node) { // IGUAL
        emitirBinario(node.getLeft(), "==", node.getRight());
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

    private void emitirBinario(PExp left, String operadorC, PExp right) {
        codigo.append("((");
        left.apply(this);
        codigo.append(") ").append(operadorC).append(" (");
        right.apply(this);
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
            codigo.append(indent)
                  .append("const ")
                  .append(tipo)
                  .append(" ")
                  .append(temp)
                  .append(" = ");
            dec.getExp().apply(this);
            codigo.append(";\n");
            codigo.append(indent)
                  .append("const ")
                  .append(tipo)
                  .append(" ")
                  .append(nome)
                  .append(" = ")
                  .append(temp)
                  .append(";\n");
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
                        codigo.append("    ld ").append(nomeC)
                              .append(" = q__ler_numero(\"").append(nomeOriginal).append("\");\n");
                    } else if (comum.getTipo() instanceof ATipoBoolTipo) {
                        codigo.append("    bool ").append(nomeC)
                              .append(" = q__ler_booleano(\"").append(nomeOriginal).append("\");\n");
                    }
                }
            }

            String chamada = nomeMain + "(" + String.join(", ", argsChamada) + ")";
            if (funcaoMain.getTipo() instanceof ATipoNumTipo) {
                codigo.append("    ld _resultado = ").append(chamada).append(";\n");
                codigo.append("    printf(\"%.15Lf\\n\", _resultado);\n");
            } else if (funcaoMain.getTipo() instanceof ATipoBoolTipo) {
                codigo.append("    bool _resultado = ").append(chamada).append(";\n");
                codigo.append("    printf(\"%s\\n\", _resultado ? \"V\" : \"F\");\n");
            }
        }
        codigo.append("    return 0;\n");
        codigo.append("}\n");
    }
}
