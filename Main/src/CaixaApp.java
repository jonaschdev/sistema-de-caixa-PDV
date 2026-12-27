import dao.*;
import model.*;
import service.LeitorCodigo;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;

public class CaixaApp {

    private static final Locale BR = Locale.forLanguageTag("pt-BR");

    /** Lançada quando a pessoa digita V em qualquer pergunta. */
    private static class Voltar extends RuntimeException {
    }

    private final Scanner scanner = new Scanner(System.in);
    private final UsuarioDAO usuarios = new UsuarioDAO();
    private final ProdutoDAO produtos = new ProdutoDAO();
    private final SessaoCaixaDAO caixas = new SessaoCaixaDAO();
    private final VendaDAO vendas = new VendaDAO();
    private final RelatorioDAO relatorios = new RelatorioDAO();
    private final LeitorCodigo leitor = new LeitorCodigo();

    public static void main(String[] args) {
        try {
            new CaixaApp().iniciar();
        } catch (NoSuchElementException e) {
            System.out.println("\nEntrada encerrada.");
        } catch (RuntimeException e) {
            System.out.println(e.getMessage());
        }
    }

    private void iniciar() {
        System.out.println("=== Sistema de Caixa ===");
        System.out.println("Digite V em qualquer pergunta para voltar.");
        while (!usuarios.existeAlgum()) {
            System.out.println("Primeiro acesso: cadastre o primeiro atendente.");
            try {
                cadastrarAtendente();
            } catch (Voltar e) {
                return;
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
        while (true) {
            System.out.println("\n--- Login (V para encerrar) ---");
            String login;
            try {
                login = texto("Login: ");
            } catch (Voltar e) {
                return;
            }
            try {
                Usuario u = usuarios.autenticar(login, texto("Senha: "));
                if (u == null) {
                    System.out.println("Login ou senha inválidos, ou usuário inativo.");
                } else {
                    menu(u);
                }
            } catch (Voltar e) {
                System.out.println("Voltando...");
            }
        }
    }

    private void menu(Usuario u) {
        while (true) {
            System.out.println("\n--- Caixa | " + u.getNome() + " ---");
            System.out.println("1 - Abrir caixa\n2 - Vender\n3 - Resumo do caixa\n4 - Fechar caixa");
            System.out.println("5 - Cadastrar produto\n6 - Cadastrar atendente\nV - Sair da conta");
            String opcao;
            try {
                opcao = texto("Opção: ");
            } catch (Voltar e) {
                return;
            }
            switch (opcao) {
                case "1" -> tentar(() -> abrirCaixa(u));
                case "2" -> tentar(() -> vender(u));
                case "3" -> tentar(this::resumo);
                case "4" -> tentar(() -> fecharCaixa(u));
                case "5" -> tentar(this::cadastrarProduto);
                case "6" -> tentar(this::cadastrarAtendente);
                default -> System.out.println("Opção inválida.");
            }
        }
    }

    private void abrirCaixa(Usuario u) {
        if (caixas.buscarAberta() != null) {
            throw new IllegalArgumentException("Já existe um caixa aberto.");
        }
        caixas.abrir(u.getId(), valor("Fundo de troco: "));
        System.out.println("Caixa aberto.");
    }

    private SessaoCaixa caixaAberto() {
        SessaoCaixa s = caixas.buscarAberta();
        if (s == null) {
            throw new IllegalArgumentException("Não há caixa aberto.");
        }
        return s;
    }

    private void vender(Usuario u) {
        SessaoCaixa s = caixaAberto();
        Venda venda = vendas.buscarAberta(s.getId());
        if (venda == null) {
            venda = vendas.iniciar(s.getId(), u.getId());
        } else {
            System.out.println("Retomando a venda #" + venda.getId() + ".");
        }
        int id = venda.getId();
        System.out.println("Leia ou digite o código. Para várias unidades: 3*7891234567895");
        System.out.println("R = remover item | P = pagar | C = cancelar a compra | V = voltar (no > a venda fica aberta)");
        while (true) {
            String entrada;
            try {
                entrada = texto("> ").toUpperCase();
            } catch (Voltar e) {
                return;
            }
            try {
                switch (entrada) {
                    case "" -> mostrarItens(id);
                    case "R" -> remover(id);
                    case "C" -> {
                        if (simNao("Cancelar a compra toda? (S/N): ")) {
                            vendas.cancelar(id);
                            System.out.println("Compra cancelada.");
                            return;
                        }
                    }
                    case "P" -> {
                        if (pagar(id)) {
                            return;
                        }
                    }
                    default -> adicionar(id, entrada);
                }
            } catch (Voltar e) {
                System.out.println("Voltando para a compra.");
            } catch (RuntimeException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    private void adicionar(int vendaId, String entrada) {
        String codigo = entrada;
        int quantidade = 1;
        if (entrada.matches("\\d{1,3}\\*\\d+")) {
            String[] partes = entrada.split("\\*");
            quantidade = Integer.parseInt(partes[0]);
            codigo = partes[1];
        }
        LeitorCodigo.Leitura l = leitor.ler(codigo);
        if (l.balanca() && quantidade != 1) {
            throw new IllegalArgumentException("Etiqueta de balança: leia uma de cada vez.");
        }
        vendas.adicionarItem(vendaId, l.produto().getId(), l.produto().getNome(), quantidade, l.preco());
        mostrarItens(vendaId);
    }

    private BigDecimal mostrarItens(int vendaId) {
        BigDecimal total = BigDecimal.ZERO;
        int n = 1;
        for (ItemVenda i : vendas.listarItens(vendaId)) {
            System.out.printf(BR, "%d) %s  %d x R$ %,.2f = R$ %,.2f%n",
                    n++, i.getNomeProduto(), i.getQuantidade(), i.getPrecoUnitario(), i.getSubtotal());
            total = total.add(i.getSubtotal());
        }
        System.out.printf(BR, "TOTAL: R$ %,.2f%n", total);
        return total;
    }

    private void remover(int vendaId) {
        mostrarItens(vendaId);
        List<ItemVenda> itens = vendas.listarItens(vendaId);
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("A venda está vazia.");
        }
        int linha = perguntar("Número da linha: ", t -> {
            int n = converterInteiro(t);
            if (n > itens.size()) {
                throw new IllegalArgumentException("Linha inexistente.");
            }
            return n;
        });
        vendas.removerItem(vendaId, itens.get(linha - 1).getId(), perguntar("Quantas unidades remover: ", CaixaApp::converterInteiro));
        mostrarItens(vendaId);
    }

    /** Pede pagamentos até cobrir o total. V desiste e volta para a compra. */
    private boolean pagar(int vendaId) {
        BigDecimal falta = mostrarItens(vendaId);
        if (falta.signum() == 0) {
            throw new IllegalArgumentException("A venda está vazia.");
        }
        Map<FormaPagamento, BigDecimal> pagos = new EnumMap<>(FormaPagamento.class);
        FormaPagamento[] formas = FormaPagamento.values();
        while (falta.signum() > 0) {
            System.out.printf(BR, "Falta: R$ %,.2f%n", falta);
            String op = texto("1-Pix 2-Crédito 3-Débito 4-Dinheiro (V volta): ");
            if (!op.matches("[1-4]")) {
                System.out.println("Forma inválida.");
                continue;
            }
            FormaPagamento forma = formas[Integer.parseInt(op) - 1];
            BigDecimal v = valor(forma == FormaPagamento.DINHEIRO ? "Valor entregue pelo cliente: " : "Valor: ");
            if (v.signum() == 0 || (forma != FormaPagamento.DINHEIRO && v.compareTo(falta) > 0)) {
                System.out.println("Valor inválido. Cartão e Pix não podem passar do que falta.");
                continue;
            }
            pagos.merge(forma, v, BigDecimal::add);
            falta = falta.subtract(v);
        }
        Venda v = vendas.finalizar(vendaId, pagos);
        System.out.printf(BR, "Venda finalizada. TROCO: R$ %,.2f%n", v.getTroco());
        return true;
    }

    private void resumo() {
        SessaoCaixa s = caixaAberto();
        relatorios.vendasDoCaixa(s.getId()).forEach(System.out::println);
        System.out.printf(BR, "Dinheiro esperado na gaveta: R$ %,.2f%n", caixas.dinheiroEsperado(s.getId()));
    }

    private void fecharCaixa(Usuario u) {
        SessaoCaixa s = caixaAberto();
        SessaoCaixa f = caixas.fechar(s.getId(), u.getId(), valor("Dinheiro contado na gaveta: "));
        System.out.printf(BR, "Caixa fechado. Diferença: R$ %,.2f%n", f.getDiferenca());
    }

    private void cadastrarProduto() {
        Produto p = new Produto();
        p.setNome(perguntar("Nome: ", t -> nome(t, 150)));
        p.setPorPeso(simNao("Vendido por peso, com etiqueta da balança? (S/N): "));
        if (p.isPorPeso()) {
            p.setCodigoBalanca(perguntar("Código na balança (4 ou 5 números): ",
                    t -> numeros(t, 4, 5)));
        } else {
            p.setCodigoBarras(perguntar("Código de barras (8 a 14 números): ", t -> numeros(t, 8, 14)));
            p.setPreco(perguntar("Preço: ", t -> {
                BigDecimal v = converterValor(t);
                if (v.signum() == 0) {
                    throw new IllegalArgumentException("O preço precisa ser maior que zero.");
                }
                return v;
            }));
        }
        produtos.cadastrar(p);
        System.out.println("Produto cadastrado.");
    }

    private void cadastrarAtendente() {
        String nome = perguntar("Nome: ", t -> nome(t, 100));
        String login = perguntar("Login: ", t -> nome(t, 50));
        String senha = perguntar("Senha (mínimo 4 caracteres): ", t -> {
            if (t.length() < 4) {
                throw new IllegalArgumentException("Senha curta demais.");
            }
            return t;
        });
        usuarios.cadastrar(nome, login, senha);
        System.out.println("Atendente cadastrado.");
    }

    private void tentar(Runnable acao) {
        try {
            acao.run();
        } catch (NoSuchElementException e) {
            throw e;
        } catch (Voltar e) {
            System.out.println("Voltando...");
        } catch (RuntimeException e) {
            System.out.println(e.getMessage());
        }
    }

    private String texto(String prompt) {
        System.out.print(prompt);
        String t = scanner.nextLine().trim();
        if (t.equalsIgnoreCase("v")) {
            throw new Voltar();
        }
        return t;
    }

    /** Repete a pergunta até a resposta ser válida. */
    private <T> T perguntar(String prompt, Function<String, T> conversor) {
        while (true) {
            try {
                return conversor.apply(texto(prompt));
            } catch (IllegalArgumentException e) {
                System.out.println("ERRO: " + e.getMessage());
            }
        }
    }

    private boolean simNao(String prompt) {
        return perguntar(prompt, t -> {
            if (!t.equalsIgnoreCase("S") && !t.equalsIgnoreCase("N")) {
                throw new IllegalArgumentException("Responda S ou N.");
            }
            return t.equalsIgnoreCase("S");
        });
    }

    private BigDecimal valor(String prompt) {
        return perguntar(prompt, CaixaApp::converterValor);
    }

    private static String nome(String t, int maximo) {
        if (t.length() > maximo || !t.matches(".*\\p{L}.*")) {
            throw new IllegalArgumentException("Digite um texto com letras, de até " + maximo + " caracteres.");
        }
        return t;
    }

    private static String numeros(String t, int minimo, int maximo) {
        if (!t.matches("\\d{" + minimo + "," + maximo + "}")) {
            throw new IllegalArgumentException("Digite somente números, de " + minimo + " a " + maximo + " dígitos.");
        }
        return t;
    }

    private static int converterInteiro(String t) {
        if (!t.matches("[1-9]\\d{0,3}")) {
            throw new IllegalArgumentException("Digite um número inteiro maior que zero.");
        }
        return Integer.parseInt(t);
    }

    /** Aceita 10 | 10,50 | 10.50 | 1.000 | 1.000,50 */
    private static BigDecimal converterValor(String t) {
        if (t.matches("\\d{1,3}(\\.\\d{3})+(,\\d{1,2})?") || t.contains(",")) {
            t = t.replace(".", "").replace(',', '.');
        }
        if (!t.matches("\\d{1,7}(\\.\\d{1,2})?")) {
            throw new IllegalArgumentException("Valor inválido. Use números, por exemplo 10,50");
        }
        return new BigDecimal(t);
    }
}
