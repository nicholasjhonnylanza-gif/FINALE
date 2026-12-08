package it.azienda.mail.common;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Messaggio implements Serializable {
    private static final long serialVersionUID = 1L;

    private int idMessaggio;
    private String mittente;
    private String destinatario;
    private String oggetto;
    private String corpoHtml;
    private LocalDateTime dataInvio;
    private boolean letto;
    private List<Allegato> allegati = new ArrayList<>();

    public Messaggio() {}

    public Messaggio(String mittente, String destinatario, String oggetto, String corpoHtml) {
        this.mittente = mittente;
        this.destinatario = destinatario;
        this.oggetto = oggetto;
        this.corpoHtml = corpoHtml;
        this.dataInvio = LocalDateTime.now();
        this.letto = false;
    }

    public int getIdMessaggio() { return idMessaggio; }
    public void setIdMessaggio(int idMessaggio) { this.idMessaggio = idMessaggio; }

    public int getId() { return idMessaggio; }
    public void setId(int id) { this.idMessaggio = id; }

    public String getMittente() { return mittente; }
    public void setMittente(String mittente) { this.mittente = mittente; }

    public String getDestinatario() { return destinatario; }
    public void setDestinatario(String destinatario) { this.destinatario = destinatario; }

    public String getOggetto() { return oggetto; }
    public void setOggetto(String oggetto) { this.oggetto = oggetto; }

    public String getCorpoHtml() { return corpoHtml; }
    public void setCorpoHtml(String corpoHtml) { this.corpoHtml = corpoHtml; }

    public String getCorpo() { return corpoHtml; }
    public void setCorpo(String corpo) { this.corpoHtml = corpo; }

    public LocalDateTime getDataInvio() { return dataInvio; }
    public void setDataInvio(LocalDateTime dataInvio) { this.dataInvio = dataInvio; }

    public boolean isLetto() { return letto; }
    public void setLetto(boolean letto) { this.letto = letto; }

    public List<Allegato> getAllegati() { return allegati; }
    public void setAllegati(List<Allegato> allegati) {
        this.allegati = (allegati != null) ? allegati : new ArrayList<>();
    }
}