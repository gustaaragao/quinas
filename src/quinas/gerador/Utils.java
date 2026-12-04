package quinas.gerador;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

import quinas.node.AAssFuncAssinatura;
import quinas.node.AAssParamComumAssParam;
import quinas.node.AAssParamFuncAssParam;
import quinas.node.AMaiusculoNomeFuncao;
import quinas.node.AMistoNomeFuncao;
import quinas.node.ATipoBoolTipo;
import quinas.node.ATipoNumTipo;
import quinas.node.PAssParam;
import quinas.node.PNomeFuncao;
import quinas.node.PTipo;

public class Utils {
    public static String converterTipo(PTipo tipoNode) {
        if (tipoNode instanceof ATipoNumTipo)
            return "ld";
        if (tipoNode instanceof ATipoBoolTipo)
            return "bool";
        throw new IllegalStateException("Tipo inesperado de PTipo: " + tipoNode);
    }

    public static String extrairNomeFuncao(PNomeFuncao nomeNode) {
        if (nomeNode instanceof AMistoNomeFuncao) {
            return ((AMistoNomeFuncao) nomeNode).getIdFuncao().getText();
        }
        if (nomeNode instanceof AMaiusculoNomeFuncao) {
            return ((AMaiusculoNomeFuncao) nomeNode).getIdConstante().getText();
        }
        throw new IllegalStateException("Tipo inesperado de PNomeFuncao: " + nomeNode);
    }

    public static String identificador(String nome) {
        return "q_" + nome;
    }

    public static String converterLiteral(String entrada) {
        // Booleano (V/F -> true/false)
        if (entrada.equals("V")) return "true";
        if (entrada.equals("F")) return "false";

        // Literal Real (12,3 -> 12.3L)
        if (entrada.contains(",")) return entrada.replace(",", ".") + "L";

        // Literal Inteiro em Binário (0b1010 -> 10.0L)
        if (entrada.startsWith("0b")) {
            BigInteger valorDecimal = new BigInteger(entrada.substring(2), 2);
            return valorDecimal.toString() + ".0L";
        }

        // Literal Decimal (10 -> 10.0L)
        return entrada + ".0L";
    }

    public static String gerarAssinatura(AAssFuncAssinatura ass, boolean incluirNome) {
        String tipoRetorno = Utils.converterTipo(ass.getTipo());
        String nome = incluirNome ? Utils.identificador(Utils.extrairNomeFuncao(ass.getNomeFuncao())) : "";

        List<PAssParam> assParams = ass.getAssParam();
        String paramsC;
        if (assParams.isEmpty()) {
            paramsC = "void";
        } else {
            List<String> lista = new ArrayList<>();
            for (PAssParam p : assParams) {
                if (p instanceof AAssParamComumAssParam) {
                    lista.add(Utils.converterTipo(((AAssParamComumAssParam) p).getTipo()));
                } else if (p instanceof AAssParamFuncAssParam) {
                    AAssFuncAssinatura subAss = (AAssFuncAssinatura) ((AAssParamFuncAssParam) p).getAssinatura();
                    lista.add(gerarAssinatura(subAss, false));
                } else {
                    throw new IllegalStateException("Tipo inesperado de PAssParam: " + p);
                }
            }
            paramsC = String.join(", ", lista);
        }

        return tipoRetorno + " (*" + nome + ")(" + paramsC + ")";
    }
}
