package it.azienda.mail.dao;

import it.azienda.mail.common.ConfigLoader;
import it.azienda.mail.common.Utente;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;

public class SessionDAO {

    private static final int SESSION_HOURS = ConfigLoader.getInt("session.hours", 8);

    public String creaSessione(int idUtente) throws SQLException {
        String tokenUuid = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiry = now.plusHours(SESSION_HOURS);

        String sql = "INSERT INTO sessioni (token_uuid, id_utente, creato_il, scadenza_il, valida) VALUES (?, ?, ?, ?, TRUE)";
        try (Connection conn = DatabaseConnectionFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, tokenUuid);
            stmt.setInt(2, idUtente);
            stmt.setTimestamp(3, Timestamp.valueOf(now));
            stmt.setTimestamp(4, Timestamp.valueOf(expiry));
            stmt.executeUpdate();
        }
        return tokenUuid;
    }

    public Utente validaToken(String tokenUuid) {
        if (tokenUuid == null || tokenUuid.isBlank()) {
            return null;
        }
        String sql = """
                SELECT u.id_utente, u.username, u.nome_completo, u.attivo
                FROM sessioni s
                JOIN utenti u ON s.id_utente = u.id_utente
                WHERE s.token_uuid = ?
                  AND s.valida = TRUE
                  AND s.scadenza_il > NOW()
                  AND u.attivo = TRUE
                """;
        try (Connection conn = DatabaseConnectionFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, tokenUuid.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new Utente(
                            rs.getInt("id_utente"),
                            rs.getString("username"),
                            rs.getString("nome_completo"),
                            rs.getBoolean("attivo")
                    );
                }
            }
        } catch (SQLException e) {
            System.err.println("[SessionDAO] Errore validazione token: " + e.getMessage());
        }
        return null;
    }

    public boolean invalidaToken(String tokenUuid) {
        if (tokenUuid == null || tokenUuid.isBlank()) {
            return false;
        }
        String sql = "UPDATE sessioni SET valida = FALSE WHERE token_uuid = ?";
        try (Connection conn = DatabaseConnectionFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, tokenUuid.trim());
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[SessionDAO] Errore invalidazione token: " + e.getMessage());
            return false;
        }
    }
}