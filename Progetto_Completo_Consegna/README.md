# Sistema di Posta Elettronica Aziendale

Applicazione client-server sviluppata in Java per la gestione della posta elettronica interna aziendale. Il sistema è progettato da zero per garantire riservatezza e controllo totale sui dati senza dipendere da provider o server di terze parti.

## Architettura del Sistema

L'infrastruttura segue un'architettura distribuita **Client-Server Multithread** ospitata su **due nodi fisici Proxmox VE** (2 macchine virtuali per ciascun host) e interconnessa tramite rete privata virtuale mesh **Tailscale (WireGuard)**:

| Nodo / Macchina | Host Fisico | IP Tailscale / Hostname | Componente | Porta | Protocollo / Formato | Ruolo |
| :--- | :--- | :--- | :--- | :---: | :--- | :--- |
| **Client Desktop** | PC Utente | `100.101.10.50` (`pc-dipendente.azienda.local`) | `mail-client` (JavaFX) | — | TCP/TLS + XML | Interfaccia grafica per login, invio e lettura email. |
| **VM 1 (Auth)** | Proxmox Host 1 | `100.101.10.11` (`auth.azienda.local`) | `server-auth` (Java) | `5001` | TCP/TLS + Credenziali | Autenticazione utenti e rilascio token di sessione. |
| **VM 4 (Database)** | Proxmox Host 1 | `100.101.10.14` (`db.azienda.local`) | `MySQL` | `3306` | SQL (JDBC) | Persistenza di utenti, sessioni, messaggi e allegati. |
| **VM 2 (Outbox)** | Proxmox Host 2 | `100.101.10.12` (`outbox.azienda.local`) | `server-outbox` (Java) | `5002` | TCP/TLS + XML | Ricezione messaggi in uscita e salvataggio su DB. |
| **VM 3 (Inbox)** | Proxmox Host 2 | `100.101.10.13` (`inbox.azienda.local`) | `server-inbox` (Java) | `5003` | TCP/TLS + XML | Recupero e invio della posta in arrivo al client. |

> **Risoluzione nomi e rete:** Tutti i nodi comunicano attraverso gli IP assegnati dalla rete VPN Tailscale (`100.x.y.z`), associati agli hostname interni `*.azienda.local` tramite file `/etc/hosts` sulle VM Linux e `C:\Windows\System32\drivers\etc\hosts` sul Client.

## Tecnologie Impiegate e Sicurezza

- **Infrastruttura & Rete:** Proxmox VE (architettura multi-host 2+2 VM), rete mesh VPN Tailscale (WireGuard), firewall `ufw` sull'interfaccia `tailscale0`.
- **Linguaggio & Build:** Java (JDK 17+), Apache Maven.
- **Interfaccia Grafica (GUI):** JavaFX (`TreeView`, `TableView`, `WebView`).
- **Rete & Concorrenza:** Java Sockets (`SSLSocket` / `SSLServerSocket`), Multithreading (`Thread` / `Runnable`).
- **Scambio Dati:** XML per il trasporto dei messaggi.
- **Database:** MySQL con driver JDBC (`mysql-connector-j`) e `PreparedStatement`.
- **Misure di Sicurezza Implementate:**
  - Password salvate tramite hashing con salt (`PBKDF2WithHmacSHA256`).
  - Autenticazione tra servizi tramite Token di Sessione temporanei (UUID).
  - Doppio livello di cifratura: tunnel VPN WireGuard (Tailscale) e connessioni applicative cifrate tramite TLS/SSL (`keystore.jks` e `truststore.jks`).
  - Accesso al Database MySQL isolato (porta `3306` aperta esclusivamente sull'interfaccia `tailscale0` verso VM 1, VM 2 e VM 3) e regolato dal principio del minimo privilegio tramite utenti SQL separati (`auth_service`, `outbox_service`, `inbox_service`).

## Struttura della Repository

Il progetto è organizzato nel seguente modo:

```text
ProgettoPostaAziendale/
├── mail-common/          # Entità condivise (Utente, Messaggio, Allegato) e parser XML
├── mail-client/          # Applicazione desktop JavaFX (PC Client)
├── server-auth/          # Server multithread di autenticazione (Proxmox Host 1 - VM 1)
├── server-outbox/        # Server multithread per l'invio messaggi (Proxmox Host 2 - VM 2)
├── server-inbox/         # Server multithread per la ricezione messaggi (Proxmox Host 2 - VM 3)
├── database/             # Script SQL MySQL per creazione tabelle, utenti e dati di test (Proxmox Host 1 - VM 4)
└── docs/                 # Documentazione di progetto (SRS, Diagrammi UML, SAL, Manuali)
```
