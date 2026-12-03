package quinas.semantico;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import quinas.analysis.DepthFirstAdapter;
import quinas.node.*;

// Analisador Semântico e Tabela de Símbolos
public class Semantico extends DepthFirstAdapter {

    // Pilha de tabelas de símbolos
    private final Deque<Map<String, Simbolo>> tabelas = new ArrayDeque<>();
    // Tipo inferido para cada nó
    private final Map<Node, String> tiposDosNos = new IdentityHashMap<>();
    
    // Acumuladores
    private final List<String> erros = new ArrayList<>();
    private final List<String> coercoes = new ArrayList<>();
    private final List<String> registroTabela = new ArrayList<>();

    public Semantico() {
        entrarEscopo("Global");
        registrarFuncoesPredefinidas();
    }

    private void registrarFuncoesPredefinidas() {
        String[] primitivas = {"Seno", "Cosseno", "Tangente", "Logaritmo"};
        List<String> paramUnico = Collections.singletonList("numero");
        for (String nome : primitivas) {
            declararSimbolo(new Simbolo(nome, "funcao_predefinida", "real", paramUnico, true, 0));
        }
    }

    public List<String> getErros() {
        return Collections.unmodifiableList(erros);
    }

    public List<String> getCoercoes() {
        return Collections.unmodifiableList(coercoes);
    }

    public boolean possuiErros() {
        return !erros.isEmpty();
    }

    public String formatarTabela() {
        return String.join(System.lineSeparator(), registroTabela);
    }

    // =========================================================================
    // Gerenciamento de escopos e tabela de símbolos
    // =========================================================================

    private void entrarEscopo(String descricao) {
        int nivel = tabelas.size();
        tabelas.push(new HashMap<>());
        String indent = "  ".repeat(nivel);
        registroTabela.add(indent + "Escopo [" + descricao + "]");
    }

    private void sairEscopo() {
        if (!tabelas.isEmpty()) {
            tabelas.pop();
        }
    }

    private void declararSimbolo(Simbolo simbolo) {
        tabelas.peek().put(simbolo.getNome(), simbolo);
        String indent = "  ".repeat(tabelas.size());
        registroTabela.add(indent + "- " + simbolo);
    }

    private Simbolo buscarSimbolo(String nome) {
        for (Map<String, Simbolo> escopo : tabelas) {
            if (escopo.containsKey(nome)) {
                return escopo.get(nome);
            }
        }
        return null;
    }

    // Durante a inicialização de uma constante (definido == false), chamadas ou
    // referências a funções externas homônimas ainda podem resolver para a função.
    private Simbolo buscarSimboloParaChamada(String nome) {
        for (Map<String, Simbolo> escopo : tabelas) {
            if (escopo.containsKey(nome)) {
                Simbolo s = escopo.get(nome);
                if (!s.isDefinido()) {
                    continue;
                }
                return s;
            }
        }
        return buscarSimbolo(nome);
    }

    private Simbolo buscarNoEscopoAtual(String nome) {
        return tabelas.peek().get(nome);
    }

    // =========================================================================
    // Sistema de tipos e registro de erros/coerções
    // =========================================================================

    private String getTipo(Node node) {
        return tiposDosNos.getOrDefault(node, "erro");
    }

    private boolean ehNumerico(String tipo) {
        return "numero".equals(tipo) || "inteiro".equals(tipo) || "real".equals(tipo);
    }

    private boolean ehBooleano(String tipo) {
        return "booleano".equals(tipo);
    }

    private boolean ehErro(String tipo) {
        return tipo == null || "erro".equals(tipo);
    }

    private boolean ehFuncao(String tipo) {
        return tipo != null && tipo.contains("[");
    }

    private boolean tiposCompativeis(String origem, String destino) {
        if (ehErro(origem) || ehErro(destino)) {
            return true;
        }
        if (ehNumerico(origem) && ehNumerico(destino)) {
            return true;
        }
        return origem.equals(destino);
    }

    private boolean ocorreCoercao(String t1, String t2) {
        return ("inteiro".equals(t1) && "real".equals(t2))
                || ("real".equals(t1) && "inteiro".equals(t2));
    }

    private String promoverNumerico(String t1, String t2) {
        if ("real".equals(t1) || "real".equals(t2)) {
            return "real";
        }
        if ("inteiro".equals(t1) && "inteiro".equals(t2)) {
            return "inteiro";
        }
        return "numero";
    }

    private void registrarErro(String mensagem) {
        erros.add("[Erro Semântico] " + mensagem);
    }

    private void registrarErro(Token tok, String mensagem) {
        if (tok != null) {
            erros.add(String.format("[Linha %d, Coluna %d] Erro Semântico: %s",
                    tok.getLine(), tok.getPos(), mensagem));
        } else {
            registrarErro(mensagem);
        }
    }

    private void registrarErro(Node referencia, String mensagem) {
        registrarErro(extrairPrimeiroToken(referencia), mensagem);
    }

    private void registrarCoercao(Node referencia, String detalhe) {
        Token tok = extrairPrimeiroToken(referencia);
        if (tok != null) {
            coercoes.add(String.format("[Linha %d, Coluna %d] Coerção implícita (inteiro -> real): %s",
                    tok.getLine(), tok.getPos(), detalhe));
        } else {
            coercoes.add("Coerção implícita (inteiro -> real): " + detalhe);
        }
    }

    // Main e declarações de função

    @Override
    public void caseAProgramaPrograma(AProgramaPrograma node) {
        List<ADecFuncaoDecFuncao> funcoes = new ArrayList<>();
        for (PDecFuncao dec : node.getDecFuncao()) {
            funcoes.add((ADecFuncaoDecFuncao) dec);
        }

        // Passo 1: registra todas as funções no escopo global e valida a Main (++)
        int totalMains = 0;
        String primeiraMain = null;

        for (ADecFuncaoDecFuncao dec : funcoes) {
            Token tokNome = extrairTokenNomeFuncao(dec.getNomeFuncao());
            String nomeFunc = tokNome.getText();

            if (dec.getModificadorFuncMain() != null) {
                totalMains++;
                if (totalMains == 1) {
                    primeiraMain = nomeFunc;
                } else {
                    registrarErro(
                            dec.getModificadorFuncMain(),
                            "múltiplas funções marcadas com '++': '" + nomeFunc
                                    + "' conflita com o ponto de entrada já definido em '" + primeiraMain + "'.");
                }
                for (PParam p : dec.getParam()) {
                    if (p instanceof AParamFuncParam) {
                        AAssFuncAssinatura ass = (AAssFuncAssinatura) ((AParamFuncParam) p).getAssinatura();
                        Token tokParam = extrairTokenNomeFuncao(ass.getNomeFuncao());
                        registrarErro(
                                tokParam,
                                "a função ponto de entrada '++' ('" + nomeFunc
                                        + "') não pode receber parâmetro do tipo função ('" + tokParam.getText() + "').");
                    }
                }
            }

            String tipoRetorno = converterTipo(dec.getTipo());
            List<String> tiposParams = new ArrayList<>();
            for (PParam p : dec.getParam()) {
                tiposParams.add(extrairTipoParametro(p));
            }

            Simbolo existente = buscarNoEscopoAtual(nomeFunc);
            if (existente != null) {
                if ("funcao_predefinida".equals(existente.getCategoria())) {
                    registrarErro(tokNome, "não é permitido redeclarar a função predefinida '" + nomeFunc + "'.");
                } else {
                    registrarErro(tokNome, "função '" + nomeFunc + "' já declarada na linha " + existente.getLinha() + ".");
                }
            } else {
                declararSimbolo(new Simbolo(nomeFunc, "funcao", tipoRetorno, tiposParams, true, tokNome.getLine()));
            }
        }

        if (totalMains == 0) {
            registrarErro("o programa deve possuir exatamente uma função marcada com '++' (ponto de entrada).");
        }

        // Passo 2: analisa parâmetros e corpo de cada função
        for (ADecFuncaoDecFuncao dec : funcoes) {
            dec.apply(this);
        }
    }

    @Override
    public void caseADecFuncaoDecFuncao(ADecFuncaoDecFuncao node) {
        Token tokNome = extrairTokenNomeFuncao(node.getNomeFuncao());
        String nomeFunc = tokNome.getText();
        String tipoRetornoEsperado = converterTipo(node.getTipo());

        entrarEscopo("Função " + nomeFunc + " (linha " + tokNome.getLine() + ")");

        for (PParam param : node.getParam()) {
            declararParametro(param);
        }

        node.getExp().apply(this);
        String tipoCorpo = getTipo(node.getExp());

        if (!tiposCompativeis(tipoCorpo, tipoRetornoEsperado)) {
            PExp expRetorno = node.getExp();
            while (expRetorno instanceof AEscopoExp) {
                expRetorno = ((AEscopoExp) expRetorno).getExp();
            }
            registrarErro(
                    expRetorno,
                    "tipo de retorno incompatível na função '" + nomeFunc
                            + "': esperado '" + tipoRetornoEsperado + "', encontrado '" + tipoCorpo + "'.");
        }

        sairEscopo();
    }

    private void declararParametro(PParam param) {
        if (param instanceof AParamComumParam) {
            AParamComumParam comum = (AParamComumParam) param;
            Token tok = comum.getIdParametro();
            String nome = tok.getText();
            String tipo = converterTipo(comum.getTipo());

            Simbolo existente = buscarNoEscopoAtual(nome);
            if (existente != null) {
                registrarErro(tok, "parâmetro '" + nome + "' já declarado nesta função (linha " + existente.getLinha() + ").");
            } else {
                declararSimbolo(new Simbolo(nome, "parametro", tipo, true, tok.getLine()));
            }
        } else if (param instanceof AParamFuncParam) {
            AAssFuncAssinatura ass = (AAssFuncAssinatura) ((AParamFuncParam) param).getAssinatura();
            Token tok = extrairTokenNomeFuncao(ass.getNomeFuncao());
            String nome = tok.getText();

            Simbolo existente = buscarNoEscopoAtual(nome);
            if (existente != null) {
                registrarErro(tok, "parâmetro de função '" + nome + "' já declarado nesta função (linha " + existente.getLinha() + ").");
            } else {
                String tipoRetorno = converterTipo(ass.getTipo());
                List<String> paramsAss = extrairParamsAssinatura(ass);
                declararSimbolo(new Simbolo(nome, "parametro_funcao", tipoRetorno, paramsAss, true, tok.getLine()));
            }
        }
    }

    // Bloco de expressão (escopo de constantes)

    @Override
    public void caseAEscopoExp(AEscopoExp node) {
        Token tokInicio = extrairPrimeiroToken(node);
        String rotulo = tokInicio != null ? "Bloco (linha " + tokInicio.getLine() + ")" : "Bloco";
        entrarEscopo(rotulo);

        for (PDecConst decConstNode : node.getDecConst()) {
            ADecConstDecConst decConst = (ADecConstDecConst) decConstNode;
            Token tokNome = decConst.getIdConstante();
            String nomeConst = tokNome.getText();
            String tipoDeclarado = converterTipo(decConst.getTipo());

            Simbolo existente = buscarNoEscopoAtual(nomeConst);
            Simbolo novoSimbolo = null;

            if (existente != null) {
                registrarErro(tokNome, "constante '" + nomeConst + "' já declarada neste escopo (linha " + existente.getLinha() + ").");
            } else {
                // Marca definido = false durante a inicialização para detectar auto-referência
                novoSimbolo = new Simbolo(nomeConst, "constante", tipoDeclarado, false, tokNome.getLine());
                declararSimbolo(novoSimbolo);
            }

            decConst.getExp().apply(this);
            String tipoExp = getTipo(decConst.getExp());

            if (!tiposCompativeis(tipoExp, tipoDeclarado)) {
                registrarErro(
                        decConst.getExp(),
                        "incompatibilidade de tipo na inicialização da constante '" + nomeConst
                                + "': esperado '" + tipoDeclarado + "', encontrado '" + tipoExp + "'.");
            } else if (novoSimbolo != null && ehNumerico(tipoDeclarado)
                    && ("inteiro".equals(tipoExp) || "real".equals(tipoExp))) {
                // Preserva o subtipo numérico (inteiro ou real) para verificar coerções e //, \
                novoSimbolo.setTipo(tipoExp);
            }

            if (novoSimbolo != null) {
                novoSimbolo.setDefinido(true);
            }
        }

        node.getExp().apply(this);
        tiposDosNos.put(node, getTipo(node.getExp()));

        sairEscopo();
    }

    // Guardas (condicional)

    @Override
    public void caseAIfElseExp(AIfElseExp node) {
        List<String> tiposRamos = new ArrayList<>();
        List<PExp> expsRamos = new ArrayList<>();

        for (PIf ifNode : node.getIfs()) {
            AIfIf ramo = (AIfIf) ifNode;
            ramo.getLeft().apply(this);
            String tipoCond = getTipo(ramo.getLeft());
            if (!ehErro(tipoCond) && !ehBooleano(tipoCond)) {
                registrarErro(ramo.getLeft(), "condição de guarda deve ser do tipo 'booleano', encontrado '" + tipoCond + "'.");
            }

            ramo.getRight().apply(this);
            tiposRamos.add(getTipo(ramo.getRight()));
            expsRamos.add(ramo.getRight());
        }

        node.getElse().apply(this);
        tiposRamos.add(getTipo(node.getElse()));
        expsRamos.add(node.getElse());

        String tipoUnificado = null;
        boolean erroDeTipo = false;

        for (int i = 0; i < tiposRamos.size(); i++) {
            String t = tiposRamos.get(i);
            if (ehErro(t)) {
                continue;
            }
            if (tipoUnificado == null) {
                tipoUnificado = t;
            } else if (ehNumerico(tipoUnificado) && ehNumerico(t)) {
                if (ocorreCoercao(tipoUnificado, t)) {
                    registrarCoercao(expsRamos.get(i), "unificação de ramos da guarda");
                }
                tipoUnificado = promoverNumerico(tipoUnificado, t);
            } else if (ehBooleano(tipoUnificado) && ehBooleano(t)) {
                // compatível
            } else {
                String esperado = ehNumerico(tipoUnificado) ? "numero" : tipoUnificado;
                registrarErro(
                        expsRamos.get(i),
                        "ramos da guarda possuem tipos incompatíveis: esperado '" + esperado + "', encontrado '" + t + "'.");
                erroDeTipo = true;
            }
        }

        tiposDosNos.put(node, (erroDeTipo || tipoUnificado == null) ? "erro" : tipoUnificado);
    }

    // Chamadas de função e funções de alta ordem

    @Override
    public void caseAChamadaFuncExp(AChamadaFuncExp node) {
        Token tokNome = extrairTokenNomeFuncao(node.getName());
        String nomeFunc = tokNome.getText();
        Simbolo simbolo = buscarSimboloParaChamada(nomeFunc);

        if (simbolo == null) {
            registrarErro(tokNome, "função '" + nomeFunc + "' não foi declarada.");
            analisarArgumentosSemAssinatura(node.getArgs());
            tiposDosNos.put(node, "erro");
            return;
        }

        if (!simbolo.isFuncao()) {
            registrarErro(
                    tokNome,
                    "identificador '" + nomeFunc + "' não é uma função (é "
                            + simbolo.getCategoria() + " do tipo '" + simbolo.getTipo() + "').");
            analisarArgumentosSemAssinatura(node.getArgs());
            tiposDosNos.put(node, "erro");
            return;
        }

        List<String> esperados = simbolo.getParams();
        List<PArg> argumentos = node.getArgs();

        if (argumentos.size() != esperados.size()) {
            registrarErro(
                    tokNome,
                    "número incorreto de argumentos na chamada de '" + nomeFunc
                            + "': esperado " + esperados.size() + ", fornecido " + argumentos.size() + ".");
        }

        for (int i = 0; i < argumentos.size(); i++) {
            String tipoEsperado = (i < esperados.size()) ? esperados.get(i) : null;
            verificarArgumento(nomeFunc, i + 1, argumentos.get(i), tipoEsperado);
        }

        tiposDosNos.put(node, simbolo.getTipo());
    }

    private void analisarArgumentosSemAssinatura(List<PArg> argumentos) {
        for (PArg arg : argumentos) {
            if (arg instanceof AExpArg) {
                PExp exp = ((AExpArg) arg).getExp();
                if (exp instanceof AIdConstExp) {
                    Simbolo s = buscarSimboloParaChamada(((AIdConstExp) exp).getIdConstante().getText());
                    if (s != null && s.isFuncao()) {
                        continue;
                    }
                }
                exp.apply(this);
            } else if (arg instanceof AArgFuncArg) {
                Token tok = ((AArgFuncArg) arg).getIdFuncao();
                if (buscarSimbolo(tok.getText()) == null) {
                    registrarErro(tok, "função '" + tok.getText() + "' passada como argumento não foi declarada.");
                }
            }
        }
    }

    private void verificarArgumento(String nomeFuncChamada, int indice, PArg arg, String tipoEsperado) {
        if (arg instanceof AArgFuncArg) {
            verificarArgumentoFuncao(nomeFuncChamada, indice, ((AArgFuncArg) arg).getIdFuncao(), tipoEsperado);
            return;
        }

        if (arg instanceof AExpArg) {
            PExp exp = ((AExpArg) arg).getExp();

            // Funções com nome todo em maiúsculas chegam na AST como AIdConstExp
            if (exp instanceof AIdConstExp) {
                Token tok = ((AIdConstExp) exp).getIdConstante();
                Simbolo s = buscarSimboloParaChamada(tok.getText());
                if (s != null && s.isFuncao()) {
                    verificarArgumentoFuncao(nomeFuncChamada, indice, tok, tipoEsperado);
                    return;
                }
            }

            exp.apply(this);
            String tipoArg = getTipo(exp);

            if (tipoEsperado != null && !tiposCompativeis(tipoArg, tipoEsperado)) {
                registrarErro(
                        exp,
                        "tipo incompatível no argumento " + indice + " de '" + nomeFuncChamada
                                + "': esperado '" + tipoEsperado + "', encontrado '" + tipoArg + "'.");
            }
        }
    }

    private void verificarArgumentoFuncao(String nomeFuncChamada, int indice, Token tokFuncArg, String tipoEsperado) {
        String nomeArg = tokFuncArg.getText();
        Simbolo simboloArg = buscarSimboloParaChamada(nomeArg);

        if (simboloArg == null) {
            registrarErro(tokFuncArg, "função '" + nomeArg + "' passada no argumento " + indice
                    + " de '" + nomeFuncChamada + "' não foi declarada.");
            return;
        }

        if (!simboloArg.isFuncao()) {
            registrarErro(tokFuncArg, "argumento " + indice + " de '" + nomeFuncChamada + "': '" + nomeArg + "' não é uma função.");
            return;
        }

        if (tipoEsperado == null) {
            return;
        }

        if (!ehFuncao(tipoEsperado)) {
            registrarErro(
                    tokFuncArg,
                    "tipo incompatível no argumento " + indice + " de '" + nomeFuncChamada
                            + "': esperado '" + tipoEsperado + "', mas foi passada a função '" + nomeArg
                            + "' de assinatura '" + simboloArg.getAssinatura() + "'.");
            return;
        }

        if (!simboloArg.getAssinatura().equals(tipoEsperado)) {
            registrarErro(
                    tokFuncArg,
                    "assinatura incompatível para função de alta ordem no argumento " + indice
                            + " de '" + nomeFuncChamada + "': esperado '" + tipoEsperado
                            + "', mas '" + nomeArg + "' possui assinatura '" + simboloArg.getAssinatura() + "'.");
        }
    }

    // =========================================================================
    // Operadores aritméticos
    // =========================================================================

    @Override
    public void caseASomaExp(ASomaExp node) {
        verificarAritmeticoBinario(node, node.getLeft(), node.getRight(), "+");
    }

    @Override
    public void caseASubExp(ASubExp node) {
        verificarAritmeticoBinario(node, node.getLeft(), node.getRight(), "-");
    }

    @Override
    public void caseAMultExp(AMultExp node) {
        verificarAritmeticoBinario(node, node.getLeft(), node.getRight(), ".");
    }

    @Override
    public void caseAPotenciacaoExp(APotenciacaoExp node) {
        node.getLeft().apply(this);
        node.getRight().apply(this);
        String esq = getTipo(node.getLeft());
        String dir = getTipo(node.getRight());

        if (validarOperandosNumericos(node, esq, dir, "´")) {
            BigInteger expConst = avaliarConstanteInteira(node.getRight());
            if (expConst != null && expConst.signum() < 0) {
                if ("inteiro".equals(esq)) {
                    registrarCoercao(node, "operador '´' com expoente negativo");
                }
                tiposDosNos.put(node, "real");
            } else {
                if (ocorreCoercao(esq, dir)) {
                    registrarCoercao(node, "operador '´' entre inteiro e real");
                }
                tiposDosNos.put(node, promoverNumerico(esq, dir));
            }
        } else {
            tiposDosNos.put(node, "erro");
        }
    }

    private BigInteger avaliarConstanteInteira(PExp exp) {
        if (exp instanceof ADecimalExp) {
            return new BigInteger(((ADecimalExp) exp).getNumeroDecimal().getText());
        }
        if (exp instanceof ABinExp) {
            String texto = ((ABinExp) exp).getNumeroBinario().getText();
            return new BigInteger(texto.substring(2), 2);
        }
        if (exp instanceof AMenosExp) {
            BigInteger inner = avaliarConstanteInteira(((AMenosExp) exp).getExp());
            return inner != null ? inner.negate() : null;
        }
        if (exp instanceof ASomaExp) {
            BigInteger l = avaliarConstanteInteira(((ASomaExp) exp).getLeft());
            BigInteger r = avaliarConstanteInteira(((ASomaExp) exp).getRight());
            return (l != null && r != null) ? l.add(r) : null;
        }
        if (exp instanceof ASubExp) {
            BigInteger l = avaliarConstanteInteira(((ASubExp) exp).getLeft());
            BigInteger r = avaliarConstanteInteira(((ASubExp) exp).getRight());
            return (l != null && r != null) ? l.subtract(r) : null;
        }
        if (exp instanceof AMultExp) {
            BigInteger l = avaliarConstanteInteira(((AMultExp) exp).getLeft());
            BigInteger r = avaliarConstanteInteira(((AMultExp) exp).getRight());
            return (l != null && r != null) ? l.multiply(r) : null;
        }
        return null;
    }

    @Override
    public void caseADivisaoRealExp(ADivisaoRealExp node) {
        node.getLeft().apply(this);
        node.getRight().apply(this);
        String esq = getTipo(node.getLeft());
        String dir = getTipo(node.getRight());

        if (validarOperandosNumericos(node, esq, dir, "/")) {
            if ("inteiro".equals(esq) || "inteiro".equals(dir)) {
                registrarCoercao(node, "operador de divisão real '/'");
            }
            tiposDosNos.put(node, "real");
        } else {
            tiposDosNos.put(node, "erro");
        }
    }

    @Override
    public void caseADivisaoInteiraExp(ADivisaoInteiraExp node) {
        verificarOperacaoInteira(node, node.getLeft(), node.getRight(), "//");
    }

    @Override
    public void caseARestoExp(ARestoExp node) {
        verificarOperacaoInteira(node, node.getLeft(), node.getRight(), "\\");
    }

    @Override
    public void caseAMenosExp(AMenosExp node) {
        node.getExp().apply(this);
        String tipo = getTipo(node.getExp());
        if (ehErro(tipo)) {
            tiposDosNos.put(node, "erro");
        } else if (!ehNumerico(tipo)) {
            registrarErro(node, "operador unário '-' requer operando do tipo 'numero', encontrado '" + tipo + "'.");
            tiposDosNos.put(node, "erro");
        } else {
            tiposDosNos.put(node, tipo);
        }
    }

    private void verificarAritmeticoBinario(Node node, PExp left, PExp right, String op) {
        left.apply(this);
        right.apply(this);
        String esq = getTipo(left);
        String dir = getTipo(right);

        if (validarOperandosNumericos(node, esq, dir, op)) {
            if (ocorreCoercao(esq, dir)) {
                registrarCoercao(node, "operador '" + op + "' entre inteiro e real");
            }
            tiposDosNos.put(node, promoverNumerico(esq, dir));
        } else {
            tiposDosNos.put(node, "erro");
        }
    }

    private void verificarOperacaoInteira(Node node, PExp left, PExp right, String op) {
        left.apply(this);
        right.apply(this);
        String esq = getTipo(left);
        String dir = getTipo(right);

        if (!validarOperandosNumericos(node, esq, dir, op)) {
            tiposDosNos.put(node, "erro");
            return;
        }

        boolean valido = true;
        if ("real".equals(esq)) {
            registrarErro(left, "operador '" + op + "' não aceita operando real (encontrado 'real').");
            valido = false;
        }
        if ("real".equals(dir)) {
            registrarErro(right, "operador '" + op + "' não aceita operando real (encontrado 'real').");
            valido = false;
        }

        tiposDosNos.put(node, valido ? "inteiro" : "erro");
    }

    private boolean validarOperandosNumericos(Node node, String esq, String dir, String op) {
        if (ehErro(esq) || ehErro(dir)) {
            return false;
        }
        boolean ok = true;
        if (!ehNumerico(esq)) {
            registrarErro(node, "operador '" + op + "' requer operandos do tipo 'numero', mas o esquerdo é '" + esq + "'.");
            ok = false;
        }
        if (!ehNumerico(dir)) {
            registrarErro(node, "operador '" + op + "' requer operandos do tipo 'numero', mas o direito é '" + dir + "'.");
            ok = false;
        }
        return ok;
    }

    // Operadores relacionais e booleanos

    @Override
    public void caseAMaiorQueExp(AMaiorQueExp node) {
        verificarRelacionalNumerico(node, node.getLeft(), node.getRight(), ">>");
    }

    @Override
    public void caseAMenorQueExp(AMenorQueExp node) {
        verificarRelacionalNumerico(node, node.getLeft(), node.getRight(), "<<");
    }

    private void verificarRelacionalNumerico(Node node, PExp left, PExp right, String op) {
        left.apply(this);
        right.apply(this);
        String esq = getTipo(left);
        String dir = getTipo(right);

        if (validarOperandosNumericos(node, esq, dir, op) && ocorreCoercao(esq, dir)) {
            registrarCoercao(node, "comparação '" + op + "' entre inteiro e real");
        }
        tiposDosNos.put(node, "booleano");
    }

    @Override
    public void caseAIgualdadeExp(AIgualdadeExp node) {
        node.getLeft().apply(this);
        node.getRight().apply(this);
        String esq = getTipo(node.getLeft());
        String dir = getTipo(node.getRight());

        if (!ehErro(esq) && !ehErro(dir)) {
            if (ehNumerico(esq) && ehNumerico(dir)) {
                if (ocorreCoercao(esq, dir)) {
                    registrarCoercao(node, "igualdade '==' entre inteiro e real");
                }
            } else if (ehBooleano(esq) && ehBooleano(dir)) {
                // polimorfismo de == sobre booleano
            } else {
                registrarErro(
                        node,
                        "operador '==' requer operandos compatíveis (ambos 'numero' ou ambos 'booleano'), encontrado '"
                                + esq + "' e '" + dir + "'.");
            }
        }
        tiposDosNos.put(node, "booleano");
    }

    @Override
    public void caseAAndExp(AAndExp node) {
        verificarBooleanoBinario(node, node.getLeft(), node.getRight(), "^");
    }

    @Override
    public void caseAOrExp(AOrExp node) {
        verificarBooleanoBinario(node, node.getLeft(), node.getRight(), "v");
    }

    private void verificarBooleanoBinario(Node node, PExp left, PExp right, String op) {
        left.apply(this);
        right.apply(this);
        String esq = getTipo(left);
        String dir = getTipo(right);

        if (!ehErro(esq) && !ehBooleano(esq)) {
            registrarErro(node, "operador lógico '" + op + "' requer operando esquerdo 'booleano', encontrado '" + esq + "'.");
        }
        if (!ehErro(dir) && !ehBooleano(dir)) {
            registrarErro(node, "operador lógico '" + op + "' requer operando direito 'booleano', encontrado '" + dir + "'.");
        }
        tiposDosNos.put(node, "booleano");
    }

    @Override
    public void caseANotExp(ANotExp node) {
        node.getExp().apply(this);
        String tipo = getTipo(node.getExp());
        if (!ehErro(tipo) && !ehBooleano(tipo)) {
            registrarErro(node, "operador lógico '¬' requer operando 'booleano', encontrado '" + tipo + "'.");
        }
        tiposDosNos.put(node, "booleano");
    }

    // Identificadores e literais

    @Override
    public void caseAIdParamExp(AIdParamExp node) {
        Token tok = node.getIdParametro();
        Simbolo simbolo = buscarSimbolo(tok.getText());
        if (simbolo == null) {
            registrarErro(tok, "parâmetro '" + tok.getText() + "' não foi declarado neste escopo.");
            tiposDosNos.put(node, "erro");
            return;
        }
        tiposDosNos.put(node, simbolo.getTipo());
    }

    @Override
    public void caseAIdConstExp(AIdConstExp node) {
        Token tok = node.getIdConstante();
        String nome = tok.getText();
        Simbolo simbolo = buscarSimbolo(nome);

        if (simbolo == null) {
            registrarErro(tok, "constante '" + nome + "' não foi declarada neste escopo.");
            tiposDosNos.put(node, "erro");
            return;
        }
        if (simbolo.isFuncao()) {
            registrarErro(tok, "função '" + nome + "' não pode ser usada diretamente como valor em expressão sem ser invocada.");
            tiposDosNos.put(node, "erro");
            return;
        }
        if (!simbolo.isDefinido()) {
            registrarErro(tok, "constante '" + nome + "' utilizada antes de ser definida/inicializada.");
            tiposDosNos.put(node, "erro");
            return;
        }
        tiposDosNos.put(node, simbolo.getTipo());
    }

    @Override
    public void caseABoolExp(ABoolExp node) {
        tiposDosNos.put(node, "booleano");
    }

    @Override
    public void caseADecimalExp(ADecimalExp node) {
        tiposDosNos.put(node, "inteiro");
    }

    @Override
    public void caseABinExp(ABinExp node) {
        tiposDosNos.put(node, "inteiro");
    }

    @Override
    public void caseARealExp(ARealExp node) {
        tiposDosNos.put(node, "real");
    }

    // Funções de apoio

    private String converterTipo(PTipo tipoNode) {
        if (tipoNode instanceof ATipoNumTipo) {
            return "numero";
        }
        if (tipoNode instanceof ATipoBoolTipo) {
            return "booleano";
        }
        return "erro";
    }

    private String extrairTipoParametro(PParam param) {
        if (param instanceof AParamComumParam) {
            return converterTipo(((AParamComumParam) param).getTipo());
        }
        if (param instanceof AParamFuncParam) {
            AAssFuncAssinatura ass = (AAssFuncAssinatura) ((AParamFuncParam) param).getAssinatura();
            return construirAssinatura(ass);
        }
        return "erro";
    }

    private List<String> extrairParamsAssinatura(AAssFuncAssinatura ass) {
        List<String> params = new ArrayList<>();
        for (PAssParam p : ass.getAssParam()) {
            if (p instanceof AAssParamComumAssParam) {
                params.add(converterTipo(((AAssParamComumAssParam) p).getTipo()));
            } else if (p instanceof AAssParamFuncAssParam) {
                AAssFuncAssinatura subAss = (AAssFuncAssinatura) ((AAssParamFuncAssParam) p).getAssinatura();
                params.add(construirAssinatura(subAss));
            }
        }
        return params;
    }

    private String construirAssinatura(AAssFuncAssinatura ass) {
        return converterTipo(ass.getTipo()) + "[" + String.join(" | ", extrairParamsAssinatura(ass)) + "]";
    }

    private Token extrairTokenNomeFuncao(PNomeFuncao nomeNode) {
        if (nomeNode instanceof AMistoNomeFuncao) {
            return ((AMistoNomeFuncao) nomeNode).getIdFuncao();
        }
        if (nomeNode instanceof AMaiusculoNomeFuncao) {
            return ((AMaiusculoNomeFuncao) nomeNode).getIdConstante();
        }
        throw new IllegalStateException("Tipo inesperado de PNomeFuncao: " + nomeNode);
    }

    private Token extrairPrimeiroToken(Node node) {
        if (node == null) {
            return null;
        }
        if (node instanceof Token) {
            return (Token) node;
        }
        final Token[] encontrado = new Token[1];
        node.apply(new DepthFirstAdapter() {
            @Override
            public void defaultCase(Node n) {
                if (encontrado[0] == null && n instanceof Token) {
                    encontrado[0] = (Token) n;
                }
            }
        });
        return encontrado[0];
    }
}
