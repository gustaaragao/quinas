package quinas;

import java.awt.GraphicsEnvironment;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;
import quinas.analysis.DepthFirstAdapter;
import quinas.node.EOF;
import quinas.node.Node;
import quinas.node.Start;
import quinas.node.Token;

/**
 * Percorre a Árvore Sintática Abstrata (AST) e exibe uma janela gráfica
 * (Swing JTree) com todos os nós expandidos.
 */
public class ASTDisplay extends DepthFirstAdapter {

    private final Deque<DefaultMutableTreeNode> parents = new ArrayDeque<>();
    private final String titulo;

    public ASTDisplay() {
        this("AST Displayer - Quinas");
    }

    public ASTDisplay(String arquivo) {
        this.titulo = "AST Displayer - Quinas (" + arquivo + ")";
    }

    @Override
    public void outStart(Start node) {
        final DefaultMutableTreeNode root = parents.pop();
        if (GraphicsEnvironment.isHeadless()) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame(titulo);
            JTree tree = new JTree(root);
            JScrollPane pane = new JScrollPane(tree);

            expandAll(tree);

            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(600, 700);
            frame.setLocationRelativeTo(null);
            frame.getContentPane().add(pane);
            frame.setVisible(true);
        });
    }

    @Override
    public void defaultIn(Node node) {
        DefaultMutableTreeNode thisNode = new DefaultMutableTreeNode(
                node.getClass().getSimpleName());
        parents.push(thisNode);
    }

    @Override
    public void defaultOut(Node node) {
        DefaultMutableTreeNode thisNode = parents.pop();
        parents.peek().add(thisNode);
    }

    @Override
    public void defaultCase(Node node) {
        if (node instanceof Token) {
            Token tok = (Token) node;
            DefaultMutableTreeNode thisNode = new DefaultMutableTreeNode(
                    tok.getText() + " [" + tok.getLine() + ":" + tok.getPos() + "]");
            parents.peek().add(thisNode);
        }
    }

    @Override
    public void caseEOF(EOF node) {
        // Ignora o token EOF na exibição gráfica
    }

    public static void expandAll(JTree tree) {
        Object root = tree.getModel().getRoot();
        if (root != null) {
            expandAll(tree, new TreePath(root));
        }
    }

    public static void expandAll(JTree tree, TreePath path) {
        for (TreePath extremal : extremalPaths(tree.getModel(), path, new ArrayList<>())) {
            tree.expandPath(extremal);
        }
    }

    public static Collection<TreePath> extremalPaths(
            TreeModel data, TreePath path, Collection<TreePath> result) {
        result.clear();
        if (data.isLeaf(path.getLastPathComponent())) {
            return result;
        }
        extremalPathsImpl(data, path, result);
        return result;
    }

    private static void extremalPathsImpl(
            TreeModel data, TreePath path, Collection<TreePath> result) {
        Object node = path.getLastPathComponent();
        boolean hasNonLeafChildren = false;
        int count = data.getChildCount(node);

        for (int i = 0; i < count; i++) {
            if (!data.isLeaf(data.getChild(node, i))) {
                hasNonLeafChildren = true;
            }
        }

        if (!hasNonLeafChildren) {
            result.add(path);
        } else {
            for (int i = 0; i < count; i++) {
                Object child = data.getChild(node, i);
                if (!data.isLeaf(child)) {
                    extremalPathsImpl(data, path.pathByAddingChild(child), result);
                }
            }
        }
    }
}
