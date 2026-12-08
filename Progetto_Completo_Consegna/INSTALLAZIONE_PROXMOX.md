# Guida all'Installazione di Proxmox VE su SSD Dedicato

> **Nota architetturale:** Questa procedura va eseguita su **entrambi i nodi fisici** dell'infrastruttura distribuita (**Proxmox Host 1** e **Proxmox Host 2**), ciascuno dotato di un **SSD dedicato esclusivamente a Proxmox VE**. Ogni host ospiterà **2 macchine virtuali** interconnesse tramite rete mesh **Tailscale**.

## Fase 0: Preparazione BIOS e chiavetta USB

Prima di avviare l'installazione, prepara il supporto di avvio e verifica le impostazioni della scheda madre.

- **Crea la chiavetta di Proxmox:** Scarica l'ultima ISO di Proxmox VE e scrivila su una chiavetta USB da almeno 4 GB usando **Rufus** (seleziona *Scrittura in modalità immagine DD* quando richiesto) oppure **BalenaEtcher**.
- **Verifica l'SSD dedicato:** Assicurati che nel PC/server sia collegato l'SSD destinato esclusivamente a Proxmox VE (tutti i dati eventualmente presenti su quel disco verranno sovrascritti).
- **Configura il BIOS:** Accendi il PC ed entra nel BIOS (di solito premendo `Canc` o `F2`). Imposta queste tre voci:
  1. **Modalità Boot:** solo `UEFI` (disattiva *CSM* o *Legacy Support*).
  2. **Secure Boot:** `Disabled` (Disattivato).
  3. **Virtualizzazione CPU:** `Enabled` (cerca *Intel VT-x* oppure *AMD-V / SVM Mode*).

## Fase 1: Installazione grafica di Proxmox VE

- **Avvia l'installer:** Inserisci la chiavetta USB, accendi il PC e selezionala dal Boot Menu della scheda madre (`F8`, `F11` o `F12`). Nella prima schermata scegli **Install Proxmox VE (Graphical)**.
- **Seleziona l'SSD dedicato:** Accetta i termini di licenza e, nella schermata *Target Harddisk*, seleziona l'SSD dedicato a Proxmox, poi clicca su **Next**.
- **Imposta posizione e password:** Inserisci `Italy` come paese, imposta il fuso orario (`Europe/Rome`) e scegli una password per l'amministratore `root` (annotala con cura). Inserisci anche un indirizzo email valido (può essere anche locale, es. `admin@pve.local`).
- **Configura la rete:** Collega il PC al router tramite cavo Ethernet. Nella schermata di rete:
  - **Hostname:** inserisci un nome univoco per il nodo (es. `pve1.local` sul primo server, `pve2.local` sul secondo).
  - **IP Address (CIDR):** assegna un IP fisso fuori dal range DHCP del router locale (es. `192.168.1.200/24`).
  - **Gateway e DNS:** inserisci l'indirizzo IP del tuo router (solitamente `192.168.1.1`).
- **Completa l'installazione:** Clicca su **Install**. Quando la barra raggiunge il 100%, scollega subito la chiavetta USB prima che il sistema si riavvii.

## Fase 2: Accesso all'interfaccia grafica (Web GUI)

Al termine del riavvio, sul monitor collegato fisicamente al server Proxmox **non comparirà un desktop grafico**, ma una schermata nera testuale con l'URL di gestione (es. `Please use your web browser to configure this server - connect to: https://192.168.1.200:8006/`). L'interfaccia grafica di Proxmox è infatti una **Web GUI** accessibile da browser.

- **Usa un secondo dispositivo sulla stessa rete:** Prendi un altro PC, un portatile oppure uno smartphone/tablet connesso al Wi-Fi dello stesso router a cui è collegato (via cavo Ethernet) il server Proxmox.
- **Apri l'indirizzo completo nel browser:** Digita nella barra degli indirizzi l'URL esatto mostrato sul monitor del server, includendo obbligatoriamente **`https://`** all'inizio e **`:8006`** alla fine (es. `https://192.168.1.200:8006`).
- **Supera l'avviso di sicurezza:** Il browser segnalerà una connessione non privata perché Proxmox utilizza un certificato autofirmato locale. Clicca su **Avanzate > Procedi comunque** (su Firefox: *Accetta il rischio e continua*).
- **Effettua il login:** Nella schermata grafica di Proxmox compila i campi come segue e clicca su **Login**:
  - **User name:** `root`
  - **Password:** la password scelta in Fase 1
  - **Realm:** lascia `Linux PAM standard authentication`
  - **Language:** seleziona `Italian` dal menu a tendina

### Se l'interfaccia web non si apre (controllo IP di rete)

Se la pagina non carica, probabilmente l'IP assegnato in Fase 1 appartiene a una sottorete diversa da quella del router (es. `192.168.1.x` su un router `192.168.0.1` o `192.168.178.1`). Per correggerlo direttamente dal monitor del server Proxmox:

1. Effettua il login sulla schermata nera con utente `root` e password.
2. Verifica l'IP attuale sull'interfaccia `vmbr0` con:
   ```bash
   ip a
   ```
3. Apri il file di configurazione di rete:
   ```bash
   nano /etc/network/interfaces
   ```
4. Aggiorna le righe `address` (es. `192.168.178.200/24`) e `gateway` (es. `192.168.178.1`) in base alla rete del tuo router. Salva con `Ctrl+O` + `Invio`, esci con `Ctrl+X` e riavvia la rete con:
   ```bash
   systemctl restart networking
   ```

## Fase 3: Configurazione iniziale di Proxmox (via Web)

Una volta entrato nell'interfaccia grafica, sistema i repository di Proxmox così da poter scaricare gli aggiornamenti gratuitamente senza errori.

- **Cambia i repository:** Nel menu a sinistra clicca sul nome del tuo nodo (`pve1` o `pve2`), poi vai su **Updates > Repositories**:
  1. Seleziona la riga `pve-enterprise` e clicca su **Disable** in alto.
  2. Seleziona la riga `ceph` (se presente con stato *enterprise*) e clicca su **Disable**.
  3. Clicca su **Add** in alto, scegli **No-Subscription** dal menu a tendina e clicca su **Add**.
- **Aggiorna il sistema:** Vai su **Updates**, clicca su **Refresh** e, al termine, clicca su **Upgrade** (confermando con `Y` nella finestra che si apre).

## Fase 4: Riavvio e verifica finale

- **Riavvia il nodo:** Dalla **Shell** di Proxmox (menu a sinistra del nodo) digita il comando per rendere attivi eventuali aggiornamenti del kernel:
  ```bash
  reboot
  ```
- **Verifica lo storage:** Al rientro nell'interfaccia web (`https://192.168.1.200:8006`), controlla nella sezione **Disks** e **local-lvm** che l'intero spazio dell'SSD dedicato sia disponibile per creare le 2 macchine virtuali assegnate al nodo.
