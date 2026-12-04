# Etapa 5: Tabela de Símbolos e Análise Semântica

> **Alunos:** Gustavo Henrique Aragão Silva, João Pedro Cardoso Arruda
---

## 1. Visão Geral e Arquitetura

A Etapa 5 adiciona a etapa de **Análise Semântica** à pipeline do compilador da linguagem **Quinas**, executada imediatamente após a construção da Árvore Sintática Abstrata (AST) pelo analisador sintático:

```text
Fonte (.qui) ─▶ Lexer ─▶ Parser (AST) ─▶ *Semântico (Tabela de Símbolos + Tipos)* ─▶ Geração de código
```

A implementação foi organizada no pacote `quinas.semantico` e integrada à classe principal `quinas.Main`. 

Todos os erros semânticos são acumulados durante o percurso completo da AST (em vez de interromper na primeira falha) e reportados com **linha e coluna** extraídas diretamente dos tokens da árvore.

| Arquivo | Papel na Etapa 5 |
| --- | --- |
| `src/quinas/semantico/Simbolo.java` | Modela cada entrada da tabela de símbolos (nome, categoria, tipo, lista de parâmetros, estado de definição e linha) e gera assinaturas estruturais de funções. |
| `src/quinas/semantico/Semantico.java` | Estende `DepthFirstAdapter` para percorrer a AST, gerenciar a pilha de escopos, validar declarações/inicializações, inferir tipos, detectar coerções e acumular erros. |
| `src/quinas/Main.java` | Invoca o analisador semântico. |

---

## 2. Tabela de Símbolos e Gerenciamento de Escopos

### 2.1 Estrutura de Dados

A tabela de símbolos é representada em `Semantico` como uma **pilha de tabelas hash**:

- `Deque<Map<String, Simbolo>> tabelas`: utiliza `ArrayDeque` como pilha de escopos e `HashMap` por nível.

- Cada objeto `Simbolo` armazena `nome`, `categoria` (`funcao_predefinida`, `funcao`, `parametro`, `parametro_funcao` ou `constante`), `tipo`, `params` (lista de tipos/assinaturas de parâmetros), `definido` (flag booleana de inicialização) e `linha`.

- O registro hierárquico `registroTabela` mantém um histórico indentado de todos os escopos abertos durante a análise para exibição.

### 2.2 Operações de Escopo e Sombreamento

- **Inserção (`declararSimbolo`) e unicidade (`buscarNoEscopoAtual`):** verifica apenas o escopo no topo da pilha, impedindo redeclarações no mesmo nível (funções duplicadas no global, parâmetros repetidos na mesma função ou constantes duplicadas no mesmo bloco).

- **Resolução léxica (`buscarSimbolo`):** percorre a pilha do escopo mais interno até o escopo global.

- **Funções predefinidas:** ao instanciar `Semantico`, o escopo `Global` é aberto e populado automaticamente com `Seno`, `Cosseno`, `Tangente` e `Logaritmo` (categoria `funcao_predefinida`, retorno `real`, parâmetro único `numero`). Tentativas de redeclarar qualquer uma delas geram erro semântico.

### 2.3 Análise em Duas Passagens e Ponto de Entrada (`++`)

No nó raiz (`caseAProgramaPrograma`), a análise das funções ocorre em **duas passagens**:

1. **Passo 1: Coleta de assinaturas globais e validação do ponto de entrada:** todas as funções do arquivo são registradas no escopo global antes da análise de seus corpos. Isso viabiliza e facilita a **recursão** (ex.: `Par` chamando `Impar` declarada mais abaixo) e chamadas independentes da ordem de declaração. Nesta etapa também se valida o marcador `++`:
   - Deve existir **exatamente uma** função marcada com `++` (erro se houver zero ou mais de uma).
   - A função marcada com `++` não pode declarar parâmetros do tipo função (pois suas entradas são lidas do ponto de entrada do programa).

2. **Passo 2: Análise dos corpos (`caseADecFuncaoDecFuncao`):** para cada função, abre-se um novo escopo, registram-se seus parâmetros comuns e funcionais, analisa-se a expressão do corpo e verifica-se a compatibilidade com o tipo de retorno declarado. Apo final, o escopo é encerrado (`sairEscopo`).

### 2.4 Escopos de Blocos e Inicialização de Constantes

Em blocos de expressão (`caseAEscopoExp`), um novo escopo é empilhado para as declarações de constantes (`dec_const+`) e desempilhado após a avaliação da expressão final do bloco, garantindo que constantes locais não vazem para escopos externos.

Para verificar **definição/inicialização**, cada constante é inserida no escopo com `definido = false` **antes** da avaliação de sua expressão inicializadora e só passa a `definido = true` após a verificação dessa expressão:

- Se a constante referenciar a si mesma durante sua inicialização (ex.: `[ numero AA [ AA + 1 ] ]`), `caseAIdConstExp` detecta `!simbolo.isDefinido()` e reporta uso antes da definição.

- Se uma constante tentar usar outra declarada posteriormente no mesmo bloco (ex.: `BB` usando `CC`), a busca não a encontra no escopo e reporta identificador não declarado.

- Em chamadas de função durante a inicialização de uma constante com nome homônimo ao de uma função externa, `buscarSimboloParaChamada` ignora símbolos ainda não definidos (`!s.isDefinido()`), resolvendo corretamente a função no escopo externo.

---

## 3. Verificação de Tipos, Coerção e Polimorfismo

### 3.1 Inferência de Tipos na AST

Cada nó de expressão avaliado tem seu tipo armazenado em `Map<Node, String> tiposDosNos`. Os tipos internos utilizados são:

- `inteiro`: atribuído a literais decimais (`ADecimalExp`), binários (`ABinExp`) e ao resultado de `//` e `\`.
- `real`: atribuído a literais reais (`ARealExp`), ao resultado de `/`, às funções matemáticas predefinidas e a potências com expoente inteiro negativo constante.
- `numero`: tipo numérico genérico vindo de declarações de parâmetros ou retornos de função (`tipo_numero`), compatível com `inteiro` e `real`.
- `booleano`: atribuído a `V`/`F`, operadores relacionais, igualdade e operadores lógicos.
- `erro`: tipo "fictício" usado após uma falha para evitar cascatas de erros secundários (`tiposCompativeis` absorve `erro`).

Quando uma constante é declarada como `numero`, seu símbolo na tabela preserva o subtipo mais específico inferido na inicialização (`inteiro` ou `real`), permitindo detectar com precisão coerções implícitas e usos indevidos de `real` em operações inteiras.

---

## 4. Chamadas de Função e Funções de Alta Ordem

Quinas permite passar funções como argumentos e declarar parâmetros funcionais com assinaturas aninhadas. Para suportar esse recurso com tipagem forte:

1. **Representação canônica de assinatura:** `Simbolo.getAssinatura()` e `construirAssinatura()` formatam qualquer tipo funcional como `retorno[param1 | param2 | ...]`, normalizando subtipos numéricos (`inteiro`/`real`) para `numero`. Por exemplo, a função `AplicarComposto` possui assinatura:
   `numero[numero | numero[numero] | numero[numero | numero[numero]]]`.
2. **Validação de chamadas (`caseAChamadaFuncExp`):**
   - Verifica se o identificador existe no escopo e representa uma função (`simbolo.isFuncao()`), impedindo invocar constantes como função.
   - Confere a **quantidade** exata entre argumentos fornecidos e parâmetros esperados.
   - Para argumentos comuns, verifica compatibilidade de tipos (`tiposCompativeis`).
   - Para argumentos funcionais (`verificarArgumentoFuncao`), verifica se o argumento existe, se é função, se o parâmetro esperado é funcional e se `simboloArg.getAssinatura().equals(tipoEsperado)`.

---

## 5. Execução e Configuração de Opções

Para executar o compilador, utiliza-se o script `./run.sh`, que recompila o projeto e invoca `quinas.Main`.

Para escolher o arquivo `.qui` analisado ou ativar/desativar as opções de visualização, é necessário editar diretamente o código de `src/quinas/Main.java`, alterando a variável `arquivo` e as flags booleanas para `true` ou `false`:

```java
String arquivo = "teste/teste.qui";
boolean mostrarDisplay = false;
boolean mostrarAst = false;
boolean mostrarTabela = true;
```

- `arquivo`: caminho do arquivo fonte `.qui` a ser analisado (padrão: `"teste/teste.qui"`).
- `mostrarTabela`: quando `true`, exibe a tabela de símbolos por escopo e as coerções implícitas (`inteiro → real`) detectadas (padrão: `true`).
- `mostrarAst`: quando `true`, imprime a árvore sintática abstrata no terminal via `ASTPrinter` (padrão: `false`).
- `mostrarDisplay`: quando `true`, abre a janela gráfica da árvore sintática abstrata via `ASTDisplay` (padrão: `false`).

Após alterar o arquivo ou qualquer flag para `true` ou `false`, basta executar novamente `./run.sh` para recompilar e rodar a análise.