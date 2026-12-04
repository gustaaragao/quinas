package quinas.semantico;

import java.util.ArrayList;
import java.util.List;

// Representa uma entrada na tabela de símbolos
public class Simbolo {

    private final String nome;
    private final String categoria;
    private String tipo;
    private final List<String> params;
    private boolean definido;
    private final int linha;

    public Simbolo(String nome, String categoria, String tipo, boolean definido, int linha) {
        this(nome, categoria, tipo, new ArrayList<>(), definido, linha);
    }

    public Simbolo(String nome, String categoria, String tipo, List<String> params, boolean definido, int linha) {
        this.nome = nome;
        this.categoria = categoria;
        this.tipo = tipo;
        this.params = new ArrayList<>(params);
        this.definido = definido;
        this.linha = linha;
    }

    public String getNome() {
        return nome;
    }

    public String getCategoria() {
        return categoria;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public List<String> getParams() {
        return params;
    }

    public boolean isDefinido() {
        return definido;
    }

    public void setDefinido(boolean definido) {
        this.definido = definido;
    }

    public int getLinha() {
        return linha;
    }

    public boolean isFuncao() {
        return "funcao".equals(categoria)
                || "funcao_predefinida".equals(categoria)
                || "parametro_funcao".equals(categoria);
    }

    // Retorna a assinatura estrutural de funções (ex.: "numero[numero | numero]")
    public String getAssinatura() {
        if (!isFuncao()) {
            return tipo;
        }
        String retornoNormalizado = ("inteiro".equals(tipo) || "real".equals(tipo)) ? "numero" : tipo;
        return retornoNormalizado + "[" + String.join(" | ", params) + "]";
    }

    @Override
    public String toString() {
        String tipoExibido = isFuncao() ? getAssinatura() : tipo;
        String pos = linha > 0 ? " (linha " + linha + ")" : "";
        return String.format("%s : %s [%s]%s", nome, tipoExibido, categoria, pos);
    }
}
