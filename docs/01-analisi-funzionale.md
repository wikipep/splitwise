# 1. Analisi funzionale — Macro-feature di Splitwise

> Fonte: analisi del prodotto Splitwise (knowledge base ufficiale, store listing iOS/Android, documentazione
> "Simplify Debts", pagina Pro) + esperienza d'uso. Le feature sono classificate in **P0 (MVP)**,
> **P1 (release 2)**, **P2 (backlog / differenziante)**.

## 1.1 Il modello mentale del prodotto

Splitwise **non è un'app di pagamenti**: è un **libro mastro condiviso** (shared ledger).
Registra chi ha pagato cosa e chi deve cosa a chi; il denaro si muove fuori dall'app (contanti,
bonifico, Venmo/PayPal/Paytm via deep link). Questa distinzione è architetturalmente cruciale:

- il core del dominio è **contabile**, non transazionale-finanziario;
- non esistono "conti" con saldo proprietario, ma **posizioni relative** fra coppie di utenti;
- ogni saldo è **derivato** da spese + rimborsi: è una *proiezione*, non una sorgente di verità;
- la correttezza al centesimo e la tracciabilità delle modifiche valgono più della latenza.

Due contesti di condivisione coesistono:

| Contesto | Descrizione | Nota |
|---|---|---|
| **Gruppo** | N membri, spese condivise, impostazioni proprie (valuta di default, simplify debts) | "Viaggio Lisbona", "Casa Via Roma" |
| **Amicizia (1:1)** | Spese fra due utenti senza gruppo ("non-group expenses") | Modellabile come gruppo implicito a 2 membri |

Il saldo mostrato in dashboard è la **somma algebrica** di tutti i contesti, aggregata per valuta.

---

## 1.2 P0 — MVP (obiettivo: primo rilascio utilizzabile end-to-end)

### F1. Identità e account
- Registrazione/login con email + password, refresh token.
- Profilo: nome, email, avatar, **valuta di default**, lingua/locale.
- Invito di un utente non ancora registrato: creazione di un **utente "fantasma"** (placeholder,
  identificato dall'email) che può partecipare alle spese ed essere rivendicato al primo login.
  *Senza questa feature l'onboarding di un gruppo reale è impossibile.*

### F2. Gruppi
- Creazione gruppo (nome, tipo: viaggio/casa/coppia/altro, valuta di default).
- Aggiunta membri via email o link d'invito con token.
- Rimozione membro **consentita solo a saldo zero** (invariante di dominio).
- Impostazione gruppo: `simplifyDebts` on/off.

### F3. Spese — il cuore del sistema
- Creazione spesa: descrizione, importo, valuta, data, categoria, note.
- **Multi-payer**: una spesa può avere più di un pagatore con importi diversi
  (vincolo: `Σ pagato == totale`).
- **Strategie di split** (vincolo: `Σ quote == totale`):
  | Strategia | Descrizione |
  |---|---|
  | `EQUAL` | parti uguali fra i partecipanti selezionati (default) |
  | `EXACT_AMOUNTS` | importo esatto per ciascuno |
  | `PERCENTAGE` | percentuali (Σ = 100%) |
  | `SHARES` | quote relative (es. 2 quote per la coppia, 1 per il single) |
  | `ADJUSTMENT` | parti uguali + supplemento/sconto individuale ("+ il mio dolce") |
- **Allocazione deterministica dei resti**: i centesimi non divisibili vanno assegnati con
  *largest remainder method* con ordinamento stabile — mai perdere o creare centesimi.
- Modifica / eliminazione (**soft delete** con ripristino) di una spesa.
- **Storico modifiche (edit history)**: ogni revisione conserva chi/quando/cosa è cambiato.

### F4. Saldi
- Saldo netto per gruppo, per membro, **separato per valuta** (mai sommare valute diverse).
- Saldo aggregato utente ("in totale ti devono X / devi Y").
- Dettaglio pairwise: "Marco deve 32,50 € a Giulia".

### F5. Settle up (saldo dei conti)
- Registrazione di un rimborso (pagamento) A → B con importo e data.
- Suggerimento dell'importo esatto a partire dal saldo corrente.
- Il rimborso è una **transazione del ledger** al pari della spesa (annullabile, storicizzata).

### F6. Semplificazione dei debiti (Simplify Debts)
- Flag per gruppo; **opera separatamente per ogni valuta**, non converte mai.
- Non altera i saldi netti individuali: riduce solo il **numero di transazioni** necessarie.
- In MVP: motore di semplificazione greedy (dettaglio algoritmico in `02-analisi-dominio.md`).

### F7. Activity feed & notifiche
- Feed cronologico degli eventi (spesa creata/modificata/eliminata, rimborso, membro aggiunto).
- Notifiche push su dispositivo + email transazionali.

### F8. API + App mobile
- API REST versionata, autenticata (JWT bearer), con **idempotenza sulle scritture**
  (indispensabile per un client mobile che può ritentare su rete instabile).

---

## 1.3 P1 — Release successive

| # | Feature | Note architetturale |
|---|---|---|
| F9 | **Multi-valuta con conversione** | Snapshot del tasso al momento della registrazione, mai ricalcolo storico. Porta `ExchangeRateProvider`. |
| F10 | **Spese ricorrenti** (affitto, bollette) | Scheduler + template di spesa; job idempotente. |
| F11 | **Commenti sulle spese** | Thread per spesa, con notifica ai partecipanti. |
| F12 | **Allegati / foto scontrino** | Object storage (S3/MinIO) via porta `AttachmentStorage`, URL pre-firmati. |
| F13 | **Promemoria di pagamento** | "Sollecita" manuale + reminder automatici a soglia di giorni. |
| F14 | **Export CSV / spreadsheet** | Per gruppo e per amicizia. |
| F15 | **Ricerca spese** | Full-text su descrizione/note + filtri (data, categoria, importo, membro). |
| F16 | **Categorie e grafici** | Breakdown per categoria e trend temporale. |
| F17 | **Split di default per gruppo** | Regola persistita e pre-applicata (es. 55/45 di coppia). |
| F18 | **Login social / OIDC** | Adapter aggiuntivo, dominio invariato. |
| F19 | **Offline-first sul mobile** | Coda di mutazioni locali + replay idempotente (vedi `04-contratti-api.md`). |

## 1.4 P2 — Backlog / differenzianti

| # | Feature | Note |
|---|---|---|
| F20 | **Scansione scontrino + itemizzazione** | OCR (porta `ReceiptScanner`, impl. cloud OCR/LLM), assegnazione voce-per-voce. È la feature Pro più caratterizzante. |
| F21 | **Deep link ai payment provider** | PayPal/Satispay/bonifico SEPA precompilato; nessuna custodia di denaro. |
| F22 | **Bilanci "totali" convertiti** | Conversione dei saldi multivaluta in una valuta di visualizzazione. |
| F23 | **Debiti con interesse / IOU semplici** | Prestiti fra utenti fuori dal contesto spesa. |
| F24 | **Web app** | Riuso della stessa API; nessun impatto sul dominio. |
| F25 | **Audit/GDPR: export & cancellazione account** | Anonimizzazione preservando l'integrità del ledger. |

---

## 1.5 Requisiti non funzionali che guidano l'architettura

1. **Correttezza monetaria assoluta** → `BigDecimal` + Value Object `Money`, mai `double`;
   scala per valuta (JPY = 0 decimali, EUR = 2, KWD = 3).
2. **Idempotenza delle scritture** → header `Idempotency-Key` su tutte le POST.
3. **Concorrenza** → due utenti che modificano la stessa spesa: optimistic locking (`version` + `ETag`/`If-Match`).
4. **Auditabilità** → append-only per revisioni e activity feed; soft delete ovunque.
5. **Il dominio non conosce Spring, JPA, Jackson** → verificato in CI con ArchUnit.
6. **API contract-first** → OpenAPI come sorgente di verità, client mobile generato.

---

## 1.6 Fuori scopo esplicito (MVP)

- Custodia o movimentazione reale di denaro (nessuna licenza PSD2 richiesta).
- Riconciliazione bancaria / open banking.
- Fatturazione elettronica o valenza fiscale dei documenti.
