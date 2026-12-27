package dao;

import model.SessaoCaixa;
import util.ConexaoFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

public class SessaoCaixaDAO {

    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("9999999999.99");
    private static final String COLUNAS = "id, usuario_abertura_id, usuario_fechamento_id, aberto_em, "
            + "fechado_em, valor_abertura, valor_fechamento, diferenca";

    public SessaoCaixa buscarAberta() {
        String sql = "SELECT " + COLUNAS + " FROM sessoes_caixa WHERE fechado_em IS NULL";
        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            return rs.next() ? mapear(rs) : null;
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao consultar o caixa: " + e.getMessage(), e);
        }
    }

    public SessaoCaixa abrir(int usuarioId, BigDecimal fundoDeTroco) {
        BigDecimal fundo = validarValor(fundoDeTroco, "fundo de troco");
        LocalDateTime agora = LocalDateTime.now().withNano(0);
        String sql = "INSERT INTO sessoes_caixa (usuario_abertura_id, aberto_em, valor_abertura) VALUES (?, ?, ?)";

        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, new String[]{"id"})) {

            stmt.setInt(1, usuarioId);
            stmt.setTimestamp(2, Timestamp.valueOf(agora));
            stmt.setBigDecimal(3, fundo);
            stmt.executeUpdate();

            SessaoCaixa sessao = new SessaoCaixa();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                keys.next();
                sessao.setId(keys.getInt(1));
            }
            sessao.setUsuarioAberturaId(usuarioId);
            sessao.setAbertoEm(agora);
            sessao.setValorAbertura(fundo);
            return sessao;
        } catch (SQLException e) {
            // O índice único ux_caixa_aberto impede dois caixas abertos, mesmo com dois computadores.
            if ("23505".equals(e.getSQLState())) {
                throw new IllegalArgumentException("Já existe um caixa aberto.");
            }
            throw new RuntimeException("Erro ao abrir o caixa: " + e.getMessage(), e);
        }
    }

    /** Dinheiro que deveria estar na gaveta: fundo de troco + vendas em dinheiro - troco dado. */
    public BigDecimal dinheiroEsperado(int sessaoId) {
        String sql = "SELECT s.valor_abertura + "
                + "COALESCE((SELECT SUM(p.valor) FROM pagamentos p JOIN vendas v ON v.id = p.venda_id "
                + "          WHERE v.sessao_id = s.id AND v.status = 'FINALIZADA' AND p.forma_pagamento = 'DINHEIRO'), 0) - "
                + "COALESCE((SELECT SUM(v.troco) FROM vendas v "
                + "          WHERE v.sessao_id = s.id AND v.status = 'FINALIZADA'), 0) "
                + "FROM sessoes_caixa s WHERE s.id = ?";
        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, sessaoId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Caixa não encontrado.");
                }
                return rs.getBigDecimal(1).setScale(2, RoundingMode.HALF_UP);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao calcular o dinheiro do caixa: " + e.getMessage(), e);
        }
    }

    public SessaoCaixa fechar(int sessaoId, int usuarioId, BigDecimal dinheiroContado) {
        BigDecimal contado = validarValor(dinheiroContado, "valor contado");
        LocalDateTime agora = LocalDateTime.now().withNano(0);

        try (Connection conn = ConexaoFactory.getConnection()) {
            conn.setAutoCommit(false);
            try {
                SessaoCaixa sessao;
                try (PreparedStatement stmt = conn.prepareStatement(
                        "SELECT " + COLUNAS + " FROM sessoes_caixa WHERE id = ? FOR UPDATE")) {
                    stmt.setInt(1, sessaoId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new IllegalArgumentException("Caixa não encontrado.");
                        }
                        sessao = mapear(rs);
                    }
                }
                if (!sessao.isAberta()) {
                    throw new IllegalArgumentException("Este caixa já está fechado.");
                }
                try (PreparedStatement stmt = conn.prepareStatement(
                        "SELECT 1 FROM vendas WHERE sessao_id = ? AND status = 'ABERTA' LIMIT 1")) {
                    stmt.setInt(1, sessaoId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            throw new IllegalArgumentException("Existe uma venda aberta. Finalize ou cancele antes de fechar o caixa.");
                        }
                    }
                }

                BigDecimal diferenca = contado.subtract(dinheiroEsperado(sessaoId)).setScale(2, RoundingMode.HALF_UP);

                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE sessoes_caixa SET usuario_fechamento_id = ?, fechado_em = ?, "
                                + "valor_fechamento = ?, diferenca = ? WHERE id = ?")) {
                    stmt.setInt(1, usuarioId);
                    stmt.setTimestamp(2, Timestamp.valueOf(agora));
                    stmt.setBigDecimal(3, contado);
                    stmt.setBigDecimal(4, diferenca);
                    stmt.setInt(5, sessaoId);
                    stmt.executeUpdate();
                }
                conn.commit();
                sessao.setUsuarioFechamentoId(usuarioId);
                sessao.setFechadoEm(agora);
                sessao.setValorFechamento(contado);
                sessao.setDiferenca(diferenca);
                return sessao;
            } catch (RuntimeException | SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao fechar o caixa: " + e.getMessage(), e);
        }
    }

    private BigDecimal validarValor(BigDecimal valor, String nome) {
        if (valor == null) {
            throw new IllegalArgumentException("Informe o " + nome + ".");
        }
        BigDecimal ajustado = valor.setScale(2, RoundingMode.HALF_UP);
        if (ajustado.signum() < 0) {
            throw new IllegalArgumentException("O " + nome + " não pode ser negativo.");
        }
        if (ajustado.compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("O " + nome + " passa do limite permitido.");
        }
        return ajustado;
    }

    private SessaoCaixa mapear(ResultSet rs) throws SQLException {
        SessaoCaixa s = new SessaoCaixa();
        s.setId(rs.getInt("id"));
        s.setUsuarioAberturaId(rs.getInt("usuario_abertura_id"));
        int fechou = rs.getInt("usuario_fechamento_id");
        if (!rs.wasNull()) {
            s.setUsuarioFechamentoId(fechou);
        }
        s.setAbertoEm(rs.getTimestamp("aberto_em").toLocalDateTime());
        Timestamp fechado = rs.getTimestamp("fechado_em");
        if (fechado != null) {
            s.setFechadoEm(fechado.toLocalDateTime());
        }
        s.setValorAbertura(rs.getBigDecimal("valor_abertura"));
        s.setValorFechamento(rs.getBigDecimal("valor_fechamento"));
        s.setDiferenca(rs.getBigDecimal("diferenca"));
        return s;
    }
}
