package dao;

import model.Usuario;
import util.ConexaoFactory;
import util.SenhaUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class UsuarioDAO {

    /** Devolve o usuário se login e senha conferem e ele está ativo; senão, null. */
    public Usuario autenticar(String login, String senha) {
        String sql = "SELECT id, nome, login, senha, ativo FROM usuarios WHERE login = ?";

        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, login);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next() && rs.getBoolean("ativo") && SenhaUtil.conferir(senha, rs.getString("senha"))) {
                    return new Usuario(rs.getInt("id"), rs.getString("nome"), rs.getString("login"), true);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao autenticar usuário: " + e.getMessage(), e);
        }
        return null;
    }

    public Usuario cadastrar(String nome, String login, String senha) {
        if (nome == null || nome.trim().isEmpty()) {
            throw new IllegalArgumentException("Informe o nome.");
        }
        if (login == null || login.trim().isEmpty() || login.length() > 50) {
            throw new IllegalArgumentException("O login deve ter de 1 a 50 caracteres.");
        }
        if (senha == null || senha.length() < 4) {
            throw new IllegalArgumentException("A senha precisa ter pelo menos 4 caracteres.");
        }
        String sql = "INSERT INTO usuarios (nome, login, senha) VALUES (?, ?, ?)";

        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, new String[]{"id"})) {

            stmt.setString(1, nome.trim());
            stmt.setString(2, login.trim());
            stmt.setString(3, SenhaUtil.gerarHash(senha));
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                keys.next();
                return new Usuario(keys.getInt(1), nome.trim(), login.trim(), true);
            }
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                throw new IllegalArgumentException("Já existe um usuário com esse login.");
            }
            throw new RuntimeException("Erro ao cadastrar usuário: " + e.getMessage(), e);
        }
    }

    public boolean existeAlgum() {
        try (Connection conn = ConexaoFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1 FROM usuarios LIMIT 1");
             ResultSet rs = stmt.executeQuery()) {
            return rs.next();
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao consultar usuários: " + e.getMessage(), e);
        }
    }
}
