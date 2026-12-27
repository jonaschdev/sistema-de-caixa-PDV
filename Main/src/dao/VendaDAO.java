package dao;

import model.FormaPagamento;
import model.ItemVenda;
import model.Venda;
import util.ConexaoFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class VendaDAO {

    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("9999999999.99");

    /** Começa uma compra nova no caixa aberto. */
    public Venda iniciar(int sessaoId, int usuarioId) {
        String sql = "INSERT INTO vendas (sessao_id, usuario_id, aberta_em) "
                + "SELECT id, ?, ? FROM sessoes_caixa WHERE id = ? AND fechado_em IS NULL FOR SHARE";
        LocalDateTime agora = LocalDateTime.now().withNano(0);

        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, new String[]{"id"})) {
            stmt.setInt(1, usuarioId);
            stmt.setTimestamp(2, Timestamp.valueOf(agora));
            stmt.setInt(3, sessaoId);
            if (stmt.executeUpdate() == 0) {
                throw new IllegalArgumentException("O caixa está fechado. Abra o caixa para vender.");
            }
            Venda v = new Venda();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                keys.next();
                v.setId(keys.getInt(1));
            }
            v.setSessaoId(sessaoId);
            v.setUsuarioId(usuarioId);
            v.setAbertaEm(agora);
            v.setStatus(Venda.Status.ABERTA);
            return v;
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao iniciar a venda: " + e.getMessage(), e);
        }
    }

    /** Venda aberta do caixa (a atendente pode ter fechado o programa no meio da compra). */
    public Venda buscarAberta(int sessaoId) {
        String sql = "SELECT id, sessao_id, usuario_id, aberta_em, status, total FROM vendas "
                + "WHERE sessao_id = ? AND status = 'ABERTA' ORDER BY id LIMIT 1";
        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, sessaoId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Venda v = new Venda();
                v.setId(rs.getInt("id"));
                v.setSessaoId(rs.getInt("sessao_id"));
                v.setUsuarioId(rs.getInt("usuario_id"));
                v.setAbertaEm(rs.getTimestamp("aberta_em").toLocalDateTime());
                v.setStatus(Venda.Status.valueOf(rs.getString("status")));
                v.setTotal(rs.getBigDecimal("total"));
                return v;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao buscar a venda: " + e.getMessage(), e);
        }
    }

    /** Soma a quantidade se o produto já está na compra; senão cria a linha. */
    public void adicionarItem(int vendaId, int produtoId, String nome, int quantidade, BigDecimal precoUnitario) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade precisa ser maior que zero.");
        }
        BigDecimal preco = precoUnitario.setScale(2, RoundingMode.HALF_UP);

        try (Connection conn = ConexaoFactory.getConnection()) {
            conn.setAutoCommit(false);
            try {
                travarAberta(conn, vendaId);
                // Item de balança (preço diferente a cada etiqueta) fica em linha própria.
                Integer existente = null;
                try (PreparedStatement stmt = conn.prepareStatement(
                        "SELECT id FROM itens_venda WHERE venda_id = ? AND produto_id = ? AND preco_unitario = ?")) {
                    stmt.setInt(1, vendaId);
                    stmt.setInt(2, produtoId);
                    stmt.setBigDecimal(3, preco);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            existente = rs.getInt(1);
                        }
                    }
                }
                if (existente != null) {
                    try (PreparedStatement stmt = conn.prepareStatement(
                            "UPDATE itens_venda SET quantidade = quantidade + ?, subtotal = (quantidade + ?) * preco_unitario WHERE id = ?")) {
                        stmt.setInt(1, quantidade);
                        stmt.setInt(2, quantidade);
                        stmt.setInt(3, existente);
                        stmt.executeUpdate();
                    }
                } else {
                    try (PreparedStatement stmt = conn.prepareStatement(
                            "INSERT INTO itens_venda (venda_id, produto_id, nome_produto, quantidade, preco_unitario, subtotal) "
                                    + "VALUES (?, ?, ?, ?, ?, ?)")) {
                        stmt.setInt(1, vendaId);
                        stmt.setInt(2, produtoId);
                        stmt.setString(3, nome);
                        stmt.setInt(4, quantidade);
                        stmt.setBigDecimal(5, preco);
                        stmt.setBigDecimal(6, preco.multiply(BigDecimal.valueOf(quantidade)));
                        stmt.executeUpdate();
                    }
                }
                recalcularTotal(conn, vendaId);
                conn.commit();
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao adicionar o item: " + e.getMessage(), e);
        }
    }

    /** Tira unidades de um item. Se chegar a zero, remove a linha. */
    public void removerItem(int vendaId, int itemId, int quantidade) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade precisa ser maior que zero.");
        }
        try (Connection conn = ConexaoFactory.getConnection()) {
            conn.setAutoCommit(false);
            try {
                travarAberta(conn, vendaId);
                int atual;
                try (PreparedStatement stmt = conn.prepareStatement(
                        "SELECT quantidade FROM itens_venda WHERE id = ? AND venda_id = ?")) {
                    stmt.setInt(1, itemId);
                    stmt.setInt(2, vendaId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Item não encontrado nesta venda.");
                        }
                        atual = rs.getInt(1);
                    }
                }
                if (quantidade >= atual) {
                    try (PreparedStatement stmt = conn.prepareStatement("DELETE FROM itens_venda WHERE id = ?")) {
                        stmt.setInt(1, itemId);
                        stmt.executeUpdate();
                    }
                } else {
                    try (PreparedStatement stmt = conn.prepareStatement(
                            "UPDATE itens_venda SET quantidade = quantidade - ?, subtotal = (quantidade - ?) * preco_unitario WHERE id = ?")) {
                        stmt.setInt(1, quantidade);
                        stmt.setInt(2, quantidade);
                        stmt.setInt(3, itemId);
                        stmt.executeUpdate();
                    }
                }
                recalcularTotal(conn, vendaId);
                conn.commit();
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao remover o item: " + e.getMessage(), e);
        }
    }

    public List<ItemVenda> listarItens(int vendaId) {
        String sql = "SELECT id, venda_id, produto_id, nome_produto, quantidade, preco_unitario, subtotal "
                + "FROM itens_venda WHERE venda_id = ? ORDER BY id";
        List<ItemVenda> itens = new ArrayList<>();
        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, vendaId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    ItemVenda i = new ItemVenda();
                    i.setId(rs.getInt("id"));
                    i.setVendaId(rs.getInt("venda_id"));
                    i.setProdutoId(rs.getInt("produto_id"));
                    i.setNomeProduto(rs.getString("nome_produto"));
                    i.setQuantidade(rs.getInt("quantidade"));
                    i.setPrecoUnitario(rs.getBigDecimal("preco_unitario"));
                    i.setSubtotal(rs.getBigDecimal("subtotal"));
                    itens.add(i);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao listar os itens: " + e.getMessage(), e);
        }
        return itens;
    }

    public void cancelar(int vendaId) {
        String sql = "UPDATE vendas SET status = 'CANCELADA', finalizada_em = ? WHERE id = ? AND status = 'ABERTA'";
        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setTimestamp(1, Timestamp.valueOf(LocalDateTime.now().withNano(0)));
            stmt.setInt(2, vendaId);
            if (stmt.executeUpdate() == 0) {
                throw new IllegalArgumentException("Esta venda não está aberta.");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao cancelar a venda: " + e.getMessage(), e);
        }
    }

    /**
     * Finaliza a venda. Os pagamentos precisam cobrir o total. O troco só sai do que foi pago em dinheiro,
     * e não pode ser maior que o dinheiro recebido.
     */
    public Venda finalizar(int vendaId, java.util.Map<FormaPagamento, BigDecimal> pagamentos) {
        if (pagamentos == null || pagamentos.isEmpty()) {
            throw new IllegalArgumentException("Informe o pagamento.");
        }
        try (Connection conn = ConexaoFactory.getConnection()) {
            conn.setAutoCommit(false);
            try {
                Venda venda = travarAberta(conn, vendaId);
                BigDecimal total = venda.getTotal();
                if (total.signum() <= 0) {
                    throw new IllegalArgumentException("A venda está vazia.");
                }
                BigDecimal pago = BigDecimal.ZERO;
                BigDecimal dinheiro = BigDecimal.ZERO;
                for (java.util.Map.Entry<FormaPagamento, BigDecimal> e : pagamentos.entrySet()) {
                    BigDecimal valor = e.getValue().setScale(2, RoundingMode.HALF_UP);
                    if (valor.signum() <= 0 || valor.compareTo(VALOR_MAXIMO) > 0) {
                        throw new IllegalArgumentException("Valor de pagamento inválido.");
                    }
                    pago = pago.add(valor);
                    if (e.getKey() == FormaPagamento.DINHEIRO) {
                        dinheiro = dinheiro.add(valor);
                    }
                }
                if (pago.compareTo(total) < 0) {
                    throw new IllegalArgumentException("Pagamento insuficiente. Faltam R$ " + total.subtract(pago).toPlainString() + ".");
                }
                BigDecimal troco = pago.subtract(total);
                if (troco.compareTo(dinheiro) > 0) {
                    throw new IllegalArgumentException("O troco não pode ser maior que o dinheiro recebido. Cartão e Pix devem ser no valor exato.");
                }
                for (java.util.Map.Entry<FormaPagamento, BigDecimal> e : pagamentos.entrySet()) {
                    try (PreparedStatement stmt = conn.prepareStatement(
                            "INSERT INTO pagamentos (venda_id, forma_pagamento, valor) VALUES (?, ?, ?)")) {
                        stmt.setInt(1, vendaId);
                        stmt.setString(2, e.getKey().name());
                        stmt.setBigDecimal(3, e.getValue().setScale(2, RoundingMode.HALF_UP));
                        stmt.executeUpdate();
                    }
                }
                LocalDateTime agora = LocalDateTime.now().withNano(0);
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE vendas SET status = 'FINALIZADA', finalizada_em = ?, troco = ? WHERE id = ?")) {
                    stmt.setTimestamp(1, Timestamp.valueOf(agora));
                    stmt.setBigDecimal(2, troco);
                    stmt.setInt(3, vendaId);
                    stmt.executeUpdate();
                }
                conn.commit();
                venda.setStatus(Venda.Status.FINALIZADA);
                venda.setFinalizadaEm(agora);
                venda.setTroco(troco);
                return venda;
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao finalizar a venda: " + e.getMessage(), e);
        }
    }

    private Venda travarAberta(Connection conn, int vendaId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT id, sessao_id, usuario_id, status, total FROM vendas WHERE id = ? FOR UPDATE")) {
            stmt.setInt(1, vendaId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Venda não encontrada.");
                }
                if (!"ABERTA".equals(rs.getString("status"))) {
                    throw new IllegalArgumentException("Esta venda não está aberta.");
                }
                Venda v = new Venda();
                v.setId(rs.getInt("id"));
                v.setSessaoId(rs.getInt("sessao_id"));
                v.setUsuarioId(rs.getInt("usuario_id"));
                v.setStatus(Venda.Status.ABERTA);
                v.setTotal(rs.getBigDecimal("total"));
                return v;
            }
        }
    }

    private void recalcularTotal(Connection conn, int vendaId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "UPDATE vendas SET total = COALESCE((SELECT SUM(subtotal) FROM itens_venda WHERE venda_id = ?), 0) WHERE id = ?")) {
            stmt.setInt(1, vendaId);
            stmt.setInt(2, vendaId);
            stmt.executeUpdate();
        }
    }
}
