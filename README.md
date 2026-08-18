# Splitwise Clone — Analisi e Architettura

Progetto di un'applicazione di gestione spese condivise (clone funzionale di Splitwise):
backend **Java 21 / Spring Boot 3** in **architettura esagonale (Ports & Adapters)**,
**app mobile Flutter** multipiattaforma, deploy **Docker + PostgreSQL**.

> **Stato: fase di analisi (step 1–4) completata, in attesa di conferma prima dell'implementazione.**
> In questa fase non è stato scritto codice applicativo: solo la documentazione di progetto.

## Documenti

| # | Documento | Contenuto |
|---|---|---|
| 1 | [Analisi funzionale](docs/01-analisi-funzionale.md) | Macro-feature Splitwise, priorità MVP / P1 / P2, requisiti non funzionali |
| 2 | [Analisi del dominio](docs/02-analisi-dominio.md) | Aggregati, Value Object, invarianti, domain service, use case, porte, modello dati |
| 3 | [Struttura del progetto](docs/03-struttura-progetto.md) | Alberi di package backend e mobile, stack mobile raccomandato, Dockerfile e docker-compose |
| 4 | [Contratti API REST](docs/04-contratti-api.md) | Creazione spesa e calcolo saldi: richieste, risposte, errori, idempotenza, flusso end-to-end |

## Decisioni architetturali chiave

| Decisione | Scelta | Motivazione sintetica |
|---|---|---|
| Struttura backend | **Multi-modulo Maven** (`domain`, `application`, `adapters/*`, `bootstrap`) | La regola di dipendenza esagonale è imposta dal compilatore, non dalla buona volontà |
| Purezza del dominio | Zero annotazioni Spring/JPA nel dominio, wiring esplicito in `bootstrap` | Dominio testabile con `new`, sostituibilità reale degli adapter |
| Modello dei saldi | **Ledger append-only, saldi derivati** (non un campo `balance`) | Impossibile la deriva contabile; proiezione materializzata solo quando serve scalare |
| Rappresentazione del denaro | VO `Money` (`BigDecimal` + valuta), JSON con `amount` come **stringa** | Nessun errore IEEE-754; arrotondamento deciso in un solo punto |
| Arrotondamento delle quote | `Money.allocate()` con *largest remainder* e ordinamento stabile | Somma delle quote sempre == totale, risultato deterministico |
| Multi-valuta | Saldi e semplificazione **separati per valuta**; tasso congelato sulla spesa | Comportamento identico a Splitwise, nessuna riscrittura del passato |
| Semplificazione debiti | Greedy max-creditore/max-debitore, ≤ n−1 transazioni, O(n log n) | Il minimo assoluto è NP-hard: euristica con il miglior rapporto qualità/costo |
| Scritture API | `Idempotency-Key` obbligatoria + `If-Match` sugli update | Prerequisito per una app mobile offline-first e per il retry sicuro |
| Persistenza | PostgreSQL + Flyway, `ddl-auto: validate` | Migrazioni versionate e revisionabili, mai DDL generato a runtime |
| Stack mobile | **Flutter** (Riverpod, drift, dio, client generato da OpenAPI) | UI identica su iOS/Android, offline-first solido, MVP più rapido |
| Contratto | **Contract-first OpenAPI** | Un solo contratto, client mobile generato, nessun drift |

## Prossimi passi proposti (dopo la conferma)

1. **Scaffolding** del multi-modulo Maven + `bootstrap` funzionante + Docker/compose eseguibili.
2. **Dominio**: `Money`, `SplitCalculator` (5 strategie), `Expense`, `BalanceCalculator`,
   `DebtSimplifier` con test unitari e property-based.
3. **Application**: use case `CreateExpense`, `GetGroupBalances`, `GetSimplifiedDebts`,
   `RecordSettlement` + porte.
4. **Adapter persistence**: entity JPA, mapper, migrazioni Flyway, test con Testcontainers.
5. **Adapter REST**: controller, DTO, gestione errori RFC 9457, idempotenza, security JWT, OpenAPI.
6. **Test end-to-end** dello scenario del §4.5 e pubblicazione dello spec OpenAPI.
7. **App Flutter**: generazione client, auth, dashboard, form spesa con split editor, schermata saldi.

## Fonti dell'analisi funzionale

- [Splitwise — sito ufficiale](https://www.splitwise.com/) e [Splitwise Pro](https://www.splitwise.com/pro)
- [Knowledge base — What is Simplify Debts?](https://kb.splitwise.com/balances-and-expenses/what-is-simplify-debts)
- [Knowledge base — How do I use Splitwise?](https://splitwise.uservoice.com/knowledgebase/articles/1088920-how-do-i-use-splitwise)
- [App Store](https://apps.apple.com/us/app/splitwise/id458023433) · [Google Play](https://play.google.com/store/apps/details?id=com.Splitwise.SplitwiseMobile)
- [Algorithm Behind Splitwise's Debt Simplification Feature](https://medium.com/@mithunmk93/algorithm-behind-splitwises-debt-simplification-feature-8ac485e97688)
- [Export delle transazioni in CSV](https://feedback.splitwise.com/knowledgebase/articles/88333-how-do-i-export-my-transactions-to-a-spreadsheet-o)
