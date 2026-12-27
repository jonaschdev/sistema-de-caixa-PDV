package dao;

import model.Produto;
import util.ConexaoFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ProdutoDAO {

    private static final String COLUNAS = "id, nome, codigo_barras, codigo_balanca, preco, por_peso, ativo";

    public Produto buscarPorCodigoBarras(String codigo) {
        return buscar("SELECT " + COLUNAS + " FROM produtos WHERE codigo_barras = ? AND ativo = TRUE", codigo);
    }

    public Produto buscarPorCodigoBalanca(String codigo) {
        return buscar("SELECT " + COLUNAS + " FROM produtos WHERE codigo_balanca = ? AND ativo = TRUE", codigo);
    }

    public Produto cadastrar(Produto p) {
        if (p.getNome() == null || p.getNome().trim().isEmpty() || p.getNome().length() > 150) {
            throw new IllegalArgumentException("O nome deve ter de 1 a 150 caracteres.");
        }
        if (vazio(p.getCodigoBarras()) && vazio(p.getCodigoBalanca())) {
            throw new IllegalArgumentException("Informe o código de barras ou o código de balança.");
        }
        if (!vazio(p.getCodigoBarras()) && !p.getCodigoBarras().matches("\\d{8,14}")) {
            throw new IllegalArgumentException("O código de barras deve ter de 8 a 14 números.");
        }
        if (!vazio(p.getCodigoBalanca()) && !p.getCodigoBalanca().matches("\\d{4,5}")) {
            throw new IllegalArgumentException("O código de balança deve ter de 4 ou 5 números.");
        }
        if (!p.isPorPeso()) {
            if (p.getPreco() == null || p.getPreco().signum() <= 0) {
                throw new IllegalArgumentException("Informe o preço do produto.");
            }
        }
        // Na etiqueta da balança o código tem 5 posições: 1234 vira 01234.
        if (!vazio(p.getCodigoBalanca()) && p.getCodigoBalanca().length() == 4) {
            p.setCodigoBalanca("0" + p.getCodigoBalanca());
        }
        String sql = "INSERT INTO produtos (nome, codigo_barras, codigo_balanca, preco, por_peso) VALUES (?, ?, ?, ?, ?)";

        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, new String[]{"id"})) {

            stmt.setString(1, p.getNome().trim());
            stmt.setString(2, vazio(p.getCodigoBarras()) ? null : p.getCodigoBarras());
            stmt.setString(3, vazio(p.getCodigoBalanca()) ? null : p.getCodigoBalanca());
            stmt.setBigDecimal(4, p.getPreco() == null ? null : p.getPreco().setScale(2, RoundingMode.HALF_UP));
            stmt.setBoolean(5, p.isPorPeso());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                keys.next();
                p.setId(keys.getInt(1));
            }
            return p;
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                throw new IllegalArgumentException("Já existe um produto com esse código.");
            }
            throw new RuntimeException("Erro ao cadastrar produto: " + e.getMessage(), e);
        }
    }

    private Produto buscar(String sql, String codigo) {
        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, codigo);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Produto p = new Produto();
                p.setId(rs.getInt("id"));
                p.setNome(rs.getString("nome"));
                p.setCodigoBarras(rs.getString("codigo_barras"));
                p.setCodigoBalanca(rs.getString("codigo_balanca"));
                p.setPreco(rs.getBigDecimal("preco"));
                p.setPorPeso(rs.getBoolean("por_peso"));
                p.setAtivo(rs.getBoolean("ativo"));
                return p;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar produto: " + e.getMessage(), e);
        }
    }

    private boolean vazio(String s) {
        return s == null || s.trim().isEmpty();
    }
}
