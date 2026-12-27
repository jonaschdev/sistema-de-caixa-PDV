package service;

import dao.ProdutoDAO;
import model.Produto;

import java.math.BigDecimal;

/**
 * Interpreta o que o leitor (ou a atendente) digitou.
 *
 * Etiqueta de balança (13 dígitos, começa com 2):
 *   2 | 5 dígitos do produto | 6 dígitos do valor total em centavos | dígito verificador
 * Se a sua balança usar outra divisão, mude só as constantes abaixo.
 */
public class LeitorCodigo {

    private static final int INICIO_PRODUTO = 1;
    private static final int INICIO_VALOR = 6;
    private static final int FIM_VALOR = 12;

    public record Leitura(Produto produto, BigDecimal preco, boolean balanca) {
    }

    private final ProdutoDAO produtoDAO = new ProdutoDAO();

    public Leitura ler(String codigo) {
        if (!codigo.matches("\\d{8,14}")) {
            throw new IllegalArgumentException("Código inválido: use de 8 a 14 números.");
        }
        if (codigo.length() == 13 && codigo.startsWith("2")) {
            if (!digitoVerificadorOk(codigo)) {
                throw new IllegalArgumentException("Etiqueta da balança com erro de leitura. Leia de novo.");
            }
            Produto p = produtoDAO.buscarPorCodigoBalanca(codigo.substring(INICIO_PRODUTO, INICIO_VALOR));
            if (p == null || !p.isPorPeso()) {
                throw new IllegalArgumentException("Produto de balança não cadastrado.");
            }
            BigDecimal valor = new BigDecimal(codigo.substring(INICIO_VALOR, FIM_VALOR)).movePointLeft(2);
            if (valor.signum() == 0) {
                throw new IllegalArgumentException("A etiqueta está com valor zero.");
            }
            return new Leitura(p, valor, true);
        }
        Produto p = produtoDAO.buscarPorCodigoBarras(codigo);
        if (p == null || p.isPorPeso()) {
            throw new IllegalArgumentException("Produto não cadastrado.");
        }
        return new Leitura(p, p.getPreco(), false);
    }

    static boolean digitoVerificadorOk(String ean13) {
        int soma = 0;
        for (int i = 0; i < 12; i++) {
            soma += (ean13.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
        }
        return (10 - soma % 10) % 10 == ean13.charAt(12) - '0';
    }
}
