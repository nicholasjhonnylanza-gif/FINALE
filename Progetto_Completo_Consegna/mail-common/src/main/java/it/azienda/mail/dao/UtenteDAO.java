package it.azienda.mail.dao;

import it.azienda.mail.common.PasswordHasher;
import it.azienda.mail.common.Utente;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;
import java.util.List;

// Classe DAO per gestire gli utenti nel database (registrazione, login e lista contatti)
public class UtenteDAO {

    // Controlla se uno username è già presente nella tabella utenti
    public boolean esisteUsername(String username) {
        String sql = "SELECT id_utente FROM utenti WHERE username = ?";
        try (Connection conn = DatabaseConnectionFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, username.trim().toLowerCase());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            return false;
        }
    }

    // Valida i dati, genera salt e hash della password e registra il nuovo utente nel DB
    public String registraUtente(String nomeCompleto, String username, String plainPassword) {
        if (nomeCompleto == null || nomeCompleto.isBlank()
                || username == null || username.isBlank()
                || plainPassword == null || plainPassword.length() < 6) {
            return "ERR|Dati di registrazione non validi (password minimo 6 caratteri).";
        }

        // Normalizza lo username in minuscolo per evitare duplicati con maiuscole diverse
        String normalizedUser = username.trim().toLowerCase();
        if (esisteUsername(normalizedUser)) {
            return "ERR|Esiste già un account con questo username aziendale.";
        }

        // Genera un salt casuale e calcola l'hash sicuro della password prima di salvarla
        String salt = PasswordHasher.generateSalt();
        String hash = PasswordHasher.hashPassword(plainPassword, salt);

        String sql = "INSERT INTO utenti (username, password_hash, salt, nome_completo, attivo) VALUES (?, ?, ?, ?, TRUE)";
        try (Connection conn = DatabaseConnectionFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, normalizedUser);
            stmt.setString(2, hash);
            stmt.setString(3, salt);
            stmt.setString(4, nomeCompleto.trim());
            stmt.executeUpdate();
            return "OK|Registrazione completata con successo.";
        } catch (SQLIntegrityConstraintViolationException e) {
            // Gestisce l'errore di chiave duplicata nel caso arrivino due registrazioni contemporanee
            return "ERR|Esiste già un account con questo username aziendale.";
        } catch (SQLException e) {
            System.err.println("[UtenteDAO] Errore registrazione: " + e.getMessage());
            return "ERR|Errore interno del database durante la registrazione.";
        }
    }

    // Verifica credenziali e stato dell'account per il login; restituisce l'oggetto Utente o null
    public Utente autentica(String username, String plainPassword) throws SQLException {
        String sql = "SELECT id_utente, username, password_hash, salt, nome_completo, attivo FROM utenti WHERE username = ?";
        try (Connection conn = DatabaseConnectionFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, username.trim().toLowerCase());
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                // Blocca l'accesso se l'account è stato disattivato
                if (!rs.getBoolean("attivo")) {
                    return null;
                }
                String storedHash = rs.getString("password_hash");
                String salt = rs.getString("salt");
                if (!PasswordHasher.verifyPassword(plainPassword, salt, storedHash)) {
                    return null;
                }
                return new Utente(
                        rs.getInt("id_utente"),
                        rs.getString("username"),
                        rs.getString("nome_completo"),
                        true
                );
            }
        }
    }

    // Restituisce tutti gli utenti attivi ordinati alfabeticamente per nome completo
    public List<Utente> listaUtentiAttivi() throws SQLException {
        String sql = "SELECT id_utente, username, nome_completo, attivo FROM utenti WHERE attivo = TRUE ORDER BY nome_completo ASC";
        List<Utente> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnectionFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                lista.add(new Utente(
                        rs.getInt("id_utente"),
                        rs.getString("username"),
                        rs.getString("nome_completo"),
                        rs.getBoolean("attivo")
                ));
            }
        }
        return lista;
    }
}