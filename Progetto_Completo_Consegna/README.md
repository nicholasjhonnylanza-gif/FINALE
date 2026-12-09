# FeiXin - Sistema di Posta Elettronica Aziendale

Applicazione distribuita client-server sviluppata in Java 17 e JavaFX per la gestione della posta elettronica interna aziendale (@azienda.local).

## Architettura Distribuita e Rete

Infrastruttura 3-Tier Client-Server Multithread distribuita su nodi Proxmox VE interconnessi tramite VPN mesh Tailscale (WireGuard) e firewall ufw:

| Nodo / Macchina | IP Tailscale / Hostname | Componente | Porta TCP | Protocollo | Ruolo |
| :--- | :--- | :--- | :---: | :--- | :--- |
| Client Desktop | PC Utente (pc-dipendente.azienda.local) | mail-client (JavaFX) | - | TLSv1.3 + XML | Interfaccia grafica desktop per login, invio, lettura e allegati |
| VM 1 (Auth) | 100.64.0.11 (auth.azienda.local) | server-auth (Java) | 5001 | TLSv1.3 + XML | Registrazione, autenticazione PBKDF2 e gestione sessioni UUID |
| VM 2 (Outbox) | 100.64.0.12 (outbox.azienda.local) | server-outbox (Java) | 5002 | TLSv1.3 + XML | Validazione token, controllo anti-spoofing e salvataggio email inviate |
| VM 3 (Inbox) | 100.64.0.13 (inbox.azienda.local) | server-inbox (Java) | 5003 | TLSv1.3 + XML | Sincronizzazione posta ricevuta/inviata, stato lettura, eliminazione e rubrica |
| VM 4 (Database) | 100.64.0.14 (db.azienda.local) | MySQL Server | 3306 | JDBC / SQL | Persistenza di utenti, sessioni, messaggi e allegati Base64 |

## Tecnologie e Sicurezza

- Linguaggio e Build: Java (JDK 17+), Apache Maven (progetto multi-modulo).
- Interfaccia Grafica: JavaFX 21 (LoginController, RegisterController, MainController, ComposeController).
- Cifratura Canale: SSLSocket e SSLServerSocket su protocollo TLSv1.3 (server-keystore.jks e client-truststore.jks).
- Credenziali e Sessioni: Hashing PBKDF2WithHmacSHA256 con salt casuale, token UUID con scadenza 8 ore e revoca al logout.
- Protezione Applicativa e DB: Parser XML DOM anti-XXE (XMLHelper), query PreparedStatement, controllo anti-spoofing sul mittente e utenti MySQL separati (auth_service, outbox_service, inbox_service).

## Compilazione ed Esecuzione

1. Compilazione: eseguire compila.bat nella cartella principale (mvn clean package).
2. Configurazione: usare config.properties con ssl.enabled=true e i rispettivi file JKS (client-truststore.jks sul client, server-keystore.jks sui server).
3. Avvio locale: eseguire avvia.bat per avviare i server in locale e aprire il client JavaFX.

## Suddivisione del Team

- Lanza Nicholas Jhonny: Modulo mail-client, modulo server-auth, sicurezza applicativa e integrazione.
- Contalbrigo Roberto: Infrastruttura Proxmox VE / VPN Tailscale e microservizi server-outbox e server-inbox.
- Zuffo Francesco: Database MySQL (posta_aziendale.sql), supporto UI/UX e testing.
