package quinas;

import java.awt.GraphicsEnvironment;
import java.io.FileReader;
import java.io.PushbackReader;
import java.nio.file.Path;
import quinas.gerador.GeradorCodigo;
import quinas.lexer.Lexer;
import quinas.node.Start;
import quinas.parser.Parser;
import quinas.semantico.Semantico;

public class Main {

    private static final String VERDE = "\u001B[32m";
    private static final String VERMELHO = "\u001B[31m";
    private static final String VERMELHO_NEGRITO = "\u001B[1;31m";
    private static final String RESET = "\u001B[0m";

    public static void main(String[] args) {
        String arquivo = "teste/teste.qui";
        String arquivoSaida = null;
        boolean mostrarDisplay = false;
        boolean mostrarAst = false;
        boolean mostrarTabela = true;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if ("--display".equals(arg)) {
                mostrarDisplay = true;
            } else if ("--ast".equals(arg)) {
                mostrarAst = true;
            } else if ("--tabela".equals(arg)) {
                mostrarTabela = true;
            } else if ("-o".equals(arg)) {
                if (i + 1 >= args.length) {
                    System.err.println(VERMELHO + "Erro: informe o caminho do arquivo após '-o'." + RESET);
                    System.exit(1);
                }
                arquivoSaida = args[++i];
            } else {
                arquivo = arg;
            }
        }

        boolean guiAtiva = mostrarDisplay && !GraphicsEnvironment.isHeadless();

        try {
            Lexer lexer = new Lexer(new PushbackReader(new FileReader(arquivo), 1024));
            Parser parser = new Parser(lexer);
            Start tree = parser.parse();

            if (mostrarAst) {
                tree.apply(new ASTPrinter());
            }

            if (guiAtiva) {
                tree.apply(new ASTDisplay(arquivo));
            }

            Semantico semantico = new Semantico();
            tree.apply(semantico);

            if (mostrarTabela) {
                System.out.println("Arquivo analisado: " + arquivo);
                System.out.println("=== Tabela de Símbolos ===");
                System.out.println(semantico.formatarTabela());
                if (!semantico.getCoercoes().isEmpty()) {
                    System.out.println("=== Coerções implícitas (inteiro -> real) ===");
                    for (String coercao : semantico.getCoercoes()) {
                        System.out.println("  - " + coercao);
                    }
                }
            }

            if (semantico.possuiErros()) {
                System.err.println(VERMELHO_NEGRITO + "Erros semânticos encontrados (" + semantico.getErros().size()
                        + "):" + RESET);
                for (String erro : semantico.getErros()) {
                    System.err.println(VERMELHO + "  * " + erro + RESET);
                }
                if (!guiAtiva) {
                    System.exit(1);
                }
            } else {
                System.out.println(VERDE + "Análise semântica concluída com sucesso! Nenhum erro encontrado." + RESET);

                String caminhoSaida = (arquivoSaida != null)
                        ? arquivoSaida
                        : derivarArquivoSaida(arquivo);

                GeradorCodigo gerador = new GeradorCodigo();
                tree.apply(gerador);
                Path destino = gerador.salvarArquivo(Path.of(caminhoSaida));
                System.out.println(VERDE + "Código C gerado em: " + destino + RESET);
            }
        } catch (Exception e) {
            System.err.println(VERMELHO_NEGRITO + "Erro: " + RESET + VERMELHO + e.getMessage() + RESET);
            System.exit(1);
        }
    }

    private static String derivarArquivoSaida(String arquivoEntrada) {
        if (arquivoEntrada.endsWith(".qui")) {
            return arquivoEntrada.substring(0, arquivoEntrada.length() - 4) + ".c";
        }
        return arquivoEntrada + ".c";
    }
}
