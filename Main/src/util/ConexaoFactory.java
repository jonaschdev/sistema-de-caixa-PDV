package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class ConexaoFactory {

    // Dá pra mudar sem mexer no código: defina as variáveis de ambiente CAIXA_DB_URL, CAIXA_DB_USER e CAIXA_DB_PASS.
    private static final String URL = env("CAIXA_DB_URL", "jdbc:postgresql://localhost:5432/sistema_caixa");
    private static final String USUARIO = env("CAIXA_DB_USER", "postgres");
    private static final String SENHA = env("CAIXA_DB_PASS", "4123");

    private static String env(String nome, String padrao) {
        String valor = System.getenv(nome);
        return (valor == null || valor.isEmpty()) ? padrao : valor;
    }

    public static Connection getConnection() {
        try {
            return DriverManager.getConnection(URL, USUARIO, SENHA);
        } catch (SQLException e) {
            throw new RuntimeException("Erro ao conectar-se no banco de dados: " + e.getMessage(), e);
        }
    }
}
