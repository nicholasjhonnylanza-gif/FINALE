package it.azienda.mail.common;

import java.io.Serializable;

public class Utente implements Serializable {
    private static final long serialVersionUID = 1L;

    private int idUtente;
    private String username;
    private String nomeCompleto;
    private boolean attivo;

    public Utente() {}

    public Utente(int idUtente, String username, String nomeCompleto, boolean attivo) {
        this.idUtente = idUtente;
        this.username = username;
        this.nomeCompleto = nomeCompleto;
        this.attivo = attivo;
    }

    public int getIdUtente() { return idUtente; }
    public void setIdUtente(int idUtente) { this.idUtente = idUtente; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getNomeCompleto() { return nomeCompleto; }
    public void setNomeCompleto(String nomeCompleto) { this.nomeCompleto = nomeCompleto; }

    public boolean isAttivo() { return attivo; }
    public void setAttivo(boolean attivo) { this.attivo = attivo; }
}