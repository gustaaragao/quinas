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
        codigo.append("#include <stdbool.h>\n");
        codigo.append("#include <math.h>\n\n");

        codigo.append("// Macros para tipos primitivos do C\n");
        codigo.append("typedef long long ll;\n");
        codigo.append("typedef long double ld;\n\n");

        // Funções Predefinidas de Seno, Cosseno, Tangente e Log
        codigo.append("// Funções matemáticas predefinidas de Quinas\n");
        codigo.append("static inline ld q_Seno(ld x) { return (ld) sin(x); }\n");
        codigo.append("static inline ld q_Cosseno(ld x) { return (ld) cos(x); }\n");
        codigo.append("static inline ld q_Tangente(ld x) { return (ld) tan(x); }\n");
        codigo.append("static inline ld q_Logaritmo(ld x) { return (ld) log10(x); }\n\n");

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
        // x = (ld) ((ll) (a) / (ll) (b))
        codigo.append("((ld)((ll)(");
        node.getLeft().apply(this);
        codigo.append(") / (ll)(");
        node.getRight().apply(this);
        codigo.append(")))");
    }

    @Override
    public void caseARestoExp(ARestoExp node) { // RESTO
        // x = (ld) ((ll) (a) % (ll) (b))
        codigo.append("((ld)((ll)(");
        node.getLeft().apply(this);
        codigo.append(") % (ll)(");
        node.getRight().apply(this);
        codigo.append(")))");
    }

    @Override
    public void caseAPotenciacaoExp(APotenciacaoExp node) { // POTENCIAÇÃO
        codigo.append("pow((");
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
            codigo.append(indent)
                  .append("const ")
                  .append(tipo)
                  .append(" ")
                  .append(nome)
                  .append(" = ");
            dec.getExp().apply(this);
            codigo.append(";\n");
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
                        codigo.append("    ld ").append(nomeC).append(";\n");
                        codigo.append("    printf(\"").append(nomeOriginal).append(" = \");\n");
                        codigo.append("    scanf(\"%Lf\", &").append(nomeC).append(");\n");
                    } else if (comum.getTipo() instanceof ATipoBoolTipo) {
                        String buf = "_buf_" + nomeOriginal;
                        codigo.append("    char ").append(buf).append("[16];\n");
                        codigo.append("    printf(\"").append(nomeOriginal).append(" = \");\n");
                        codigo.append("    scanf(\"%15s\", ").append(buf).append(");\n");
                        codigo.append("    bool ").append(nomeC).append(" = (")
                              .append(buf).append("[0] == 'V' || ")
                              .append(buf).append("[0] == 'v' || ")
                              .append(buf).append("[0] == '1');\n");
                    }
                } else {
                    throw new UnsupportedOperationException(
                            "A função ponto de entrada '++' não suporta parâmetro do tipo função.");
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
