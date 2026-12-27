package dao;

import util.ConexaoFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RelatorioDAO {

    /** Uma linha por venda do caixa: quando, quem, situação, total, pagamentos e troco. */
    public List<String> vendasDoCaixa(int sessaoId) {
        String sql = "SELECT v.id, v.aberta_em, u.nome, v.status, v.total, v.troco, "
                + "COALESCE((SELECT string_agg(p.forma_pagamento || ' R$ ' || replace(p.valor::text, '.', ','), ' + ' ORDER BY p.id) "
                + "          FROM pagamentos p WHERE p.venda_id = v.id), '-') AS pagos "
                + "FROM vendas v JOIN usuarios u ON u.id = v.usuario_id WHERE v.sessao_id = ? ORDER BY v.id";
        DateTimeFormatter formato = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        List<String> linhas = new ArrayList<>();
        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, sessaoId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    linhas.add(String.format(Locale.forLanguageTag("pt-BR"),
                            "#%d  %s  %s  %s  total R$ %,.2f  (%s)  troco R$ %,.2f",
                            rs.getInt("id"), rs.getTimestamp("aberta_em").toLocalDateTime().format(formato),
                            rs.getString("nome"), rs.getString("status"), rs.getBigDecimal("total"),
                            rs.getString("pagos"), rs.getBigDecimal("troco")));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao gerar o relatório: " + e.getMessage(), e);
        }
        return linhas;
    }
}
