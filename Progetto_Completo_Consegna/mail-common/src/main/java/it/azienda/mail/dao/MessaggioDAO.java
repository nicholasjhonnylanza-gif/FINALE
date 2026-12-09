package it.azienda.mail.dao;

import it.azienda.mail.common.Allegato;
import it.azienda.mail.common.Messaggio;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// Classe DAO per gestire tutte le operazioni sul database legate ai messaggi e agli allegati
public class MessaggioDAO {

    // Salva un nuovo messaggio (e gli eventuali allegati) nel DB usando una transazione
    public String salvaMessaggio(int mittenteId, String destinatarioUsername, String oggetto, String corpoHtml, List<Allegato> allegati) {
        String findRecipientSql = "SELECT id_utente FROM utenti WHERE username = ? AND attivo = TRUE";
        String allUsersSql = "SELECT id_utente FROM utenti WHERE attivo = TRUE";
        String insertMsgSql = "INSERT INTO messaggi (mittente_id, destinatario_id, oggetto, corpo_html, data_invio, letto) VALUES (?, ?, ?, ?, NOW(), FALSE)";
        String insertAttSql = "INSERT INTO allegati (id_messaggio, nome_file, mime_type, contenuto_base64, dimensione_byte) VALUES (?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnectionFactory.getConnection()) {
            // Disabilita l'autocommit per gestire la transazione manualmente (tutto o niente)
            conn.setAutoCommit(false);
            try {
                List<Integer> recipientIds = new ArrayList<>();
                // Se il destinatario è l'indirizzo broadcast, recupera tutti gli utenti attivi
                if ("tutti@azienda.local".equalsIgnoreCase(destinatarioUsername)) {
                    try (PreparedStatement allStmt = conn.prepareStatement(allUsersSql);
                         ResultSet rs = allStmt.executeQuery()) {
                        while (rs.next()) {
                            recipientIds.add(rs.getInt("id_utente"));
                        }
                    }
                    if (recipientIds.isEmpty()) {
                        conn.rollback();
                        return "ERR|Nessun destinatario attivo disponibile.";
                    }
                } else {
                    // Altrimenti cerca l'ID del singolo destinatario verificando che sia attivo
                    try (PreparedStatement findStmt = conn.prepareStatement(findRecipientSql)) {
                        findStmt.setString(1, destinatarioUsername.trim().toLowerCase());
                        try (ResultSet rs = findStmt.executeQuery()) {
                            if (!rs.next()) {
                                conn.rollback();
                                return "ERR|Destinatario inesistente o disattivato: " + destinatarioUsername;
                            }
                            recipientIds.add(rs.getInt("id_utente"));
                        }
                    }
                }

                // Inserisce una copia del messaggio (e dei suoi allegati) per ogni destinatario
                for (int recipientId : recipientIds) {
                    int generatedMsgId;
                    try (PreparedStatement msgStmt = conn.prepareStatement(insertMsgSql, Statement.RETURN_GENERATED_KEYS)) {
                        msgStmt.setInt(1, mittenteId);
                        msgStmt.setInt(2, recipientId);
                        msgStmt.setString(3, oggetto);
                        msgStmt.setString(4, corpoHtml);
                        msgStmt.executeUpdate();
                        // Recupera l'ID auto-incrementale appena creato per collegarci gli allegati
                        try (ResultSet keys = msgStmt.getGeneratedKeys()) {
                            if (!keys.next()) {
                                throw new SQLException("ID messaggio non generato.");
                            }
                            generatedMsgId = keys.getInt(1);
                        }
                    }

                    // Se ci sono allegati, li inserisce tutti insieme tramite batch
                    if (allegati != null && !allegati.isEmpty()) {
                        try (PreparedStatement attStmt = conn.prepareStatement(insertAttSql)) {
                            for (Allegato a : allegati) {
                                attStmt.setInt(1, generatedMsgId);
                                attStmt.setString(2, a.getNomeFile());
                                attStmt.setString(3, a.getMimeType());
                                attStmt.setString(4, a.getContenutoBase64());
                                attStmt.setLong(5, a.getDimensioneByte());
                                attStmt.addBatch();
                            }
                            attStmt.executeBatch();
                        }
                    }
                }

                // Conferma definitivamente tutte le operazioni nel database
                conn.commit();
                return recipientIds.size() > 1
                        ? "OK|Messaggio inviato a " + recipientIds.size() + " utenti."
                        : "OK|Messaggio inviato con successo.";
            } catch (Exception ex) {
                // In caso di errore annulla tutte le modifiche fatte finora
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (Exception e) {
            System.err.println("[MessaggioDAO] Errore salvataggio messaggio: " + e.getMessage());
            return "ERR|Errore salvataggio messaggio nel database.";
        }
    }

    // Restituisce i messaggi ricevuti dall'utente (escludendo quelli che ha eliminato)
    public List<Messaggio> getPostaInArrivo(int idUtente) throws SQLException {
        String sql = """
                SELECT m.id_messaggio, u_mit.username AS mittente, u_dest.username AS destinatario,
                       m.oggetto, m.corpo_html, m.data_invio, m.letto
                FROM messaggi m
                JOIN utenti u_mit ON m.mittente_id = u_mit.id_utente
                JOIN utenti u_dest ON m.destinatario_id = u_dest.id_utente
                WHERE m.destinatario_id = ? AND m.eliminato_destinatario = FALSE
                ORDER BY m.data_invio DESC
                """;
        return eseguiQueryMessaggi(sql, idUtente);
    }

    // Restituisce i messaggi inviati dall'utente (escludendo quelli che ha eliminato)
    public List<Messaggio> getPostaInviata(int idUtente) throws SQLException {
        String sql = """
                SELECT m.id_messaggio, u_mit.username AS mittente, u_dest.username AS destinatario,
                       m.oggetto, m.corpo_html, m.data_invio, m.letto
                FROM messaggi m
                JOIN utenti u_mit ON m.mittente_id = u_mit.id_utente
                JOIN utenti u_dest ON m.destinatario_id = u_dest.id_utente
                WHERE m.mittente_id = ? AND m.eliminato_mittente = FALSE
                ORDER BY m.data_invio DESC
                """;
        return eseguiQueryMessaggi(sql, idUtente);
    }

    // Metodo di supporto che esegue la query e trasforma le righe del ResultSet in oggetti Messaggio
    private List<Messaggio> eseguiQueryMessaggi(String sql, int idUtente) throws SQLException {
        List<Messaggio> lista = new ArrayList<>();
        try (Connection conn = DatabaseConnectionFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, idUtente);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Messaggio m = new Messaggio();
                    int idMsg = rs.getInt("id_messaggio");
                    m.setIdMessaggio(idMsg);
                    m.setMittente(rs.getString("mittente"));
                    m.setDestinatario(rs.getString("destinatario"));
                    m.setOggetto(rs.getString("oggetto"));
                    m.setCorpoHtml(rs.getString("corpo_html"));
                    Timestamp ts = rs.getTimestamp("data_invio");
                    m.setDataInvio(ts != null ? ts.toLocalDateTime() : LocalDateTime.now());
                    m.setLetto(rs.getBoolean("letto"));
                    m.setAllegati(caricaAllegati(conn, idMsg));
                    lista.add(m);
                }
            }
        }
        return lista;
    }

    // Carica dal database tutti gli allegati collegati a un determinato messaggio
    private List<Allegato> caricaAllegati(Connection conn, int idMessaggio) throws SQLException {
        String sql = "SELECT id_allegato, nome_file, mime_type, contenuto_base64, dimensione_byte FROM allegati WHERE id_messaggio = ?";
        List<Allegato> allegati = new ArrayList<>();
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, idMessaggio);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Allegato a = new Allegato();
                    a.setIdAllegato(rs.getInt("id_allegato"));
                    a.setIdMessaggio(idMessaggio);
                    a.setNomeFile(rs.getString("nome_file"));
                    a.setMimeType(rs.getString("mime_type"));
                    a.setContenutoBase64(rs.getString("contenuto_base64"));
                    a.setDimensioneByte(rs.getLong("dimensione_byte"));
                    allegati.add(a);
                }
            }
        }
        return allegati;
    }

    // Aggiorna lo stato del messaggio impostandolo come letto (solo se l'utente è il destinatario)
    public boolean segnaComeLetto(int idUtente, int idMessaggio) {
        String sql = "UPDATE messaggi SET letto = TRUE WHERE id_messaggio = ? AND destinatario_id = ?";
        try (Connection conn = DatabaseConnectionFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, idMessaggio);
            stmt.setInt(2, idUtente);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            return false;
        }
    }

    // Cancellazione logica (soft delete): nasconde il messaggio solo dal lato di chi lo elimina (inbox o inviati)
    public boolean eliminaMessaggio(int idUtente, int idMessaggio, boolean isInbox) {
        String sql = isInbox
                ? "UPDATE messaggi SET eliminato_destinatario = TRUE WHERE id_messaggio = ? AND destinatario_id = ?"
                : "UPDATE messaggi SET eliminato_mittente = TRUE WHERE id_messaggio = ? AND mittente_id = ?";
        try (Connection conn = DatabaseConnectionFactory.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, idMessaggio);
            stmt.setInt(2, idUtente);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            return false;
        }
    }
}