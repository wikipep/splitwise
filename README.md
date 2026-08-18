# Splitwise Clone

Applicazione di gestione spese condivise: backend **Java 21 / Spring Boot 3** in **architettura
esagonale (Ports & Adapters)**, app mobile **Flutter** (iOS + Android), deploy **Docker +
PostgreSQL 16**.

```
splitwise/
├── docs/                 analisi funzionale, dominio, struttura, contratti API
├── splitwise-backend/    multi-modulo Maven: domain, application, adapters, bootstrap
└── splitwise-mobile/     app Flutter
```

## Avvio rapido

```bash
# Backend: build completa con test
cd splitwise-backend && mvn verify

# Backend + PostgreSQL in Docker
docker compose up --build
#   API           http://localhost:8080/api/v1
#   OpenAPI       http://localhost:8080/swagger-ui.html
#   Readiness     http://localhost:8080/actuator/health/readiness

# App mobile
cd splitwise-mobile
flutter pub get
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080/api/v1   # emulatore Android
```

## Stato

| Componente | Stato |
|---|---|
| Dominio (Money, split, saldi, semplificazione debiti) | completo, 47 test |
| Casi d'uso e porte | completi, test di flusso con adapter in memoria |
| Adapter persistenza (JPA + Flyway, outbox, idempotenza) | completo |
| Adapter REST (auth, gruppi, spese, saldi, rimborsi, activity) | completo |
| Docker / docker-compose | completo |
| App Flutter | schermate principali del flusso MVP; non compilata in questo ambiente (SDK assente) |
| Multi-valuta con conversione, ricorrenti, allegati, OCR | non iniziati (P1/P2, vedi `docs/01`) |

**72 test eseguiti, tutti verdi.** I 2 test Testcontainers su PostgreSQL reale vengono saltati
quando manca un daemon Docker e girano in CI.

## Documenti di progetto

| # | Documento | Contenuto |
|---|---|---|
| 1 | [Analisi funzionale](docs/01-analisi-funzionale.md) | Macro-feature, priorità MVP / P1 / P2, requisiti non funzionali |
| 2 | [Analisi del dominio](docs/02-analisi-dominio.md) | Aggregati, value object, invarianti, domain service, use case, porte, modello dati |
| 3 | [Struttura del progetto](docs/03-struttura-progetto.md) | Package backend e mobile, stack mobile, Dockerfile e compose |
| 4 | [Contratti API REST](docs/04-contratti-api.md) | Creazione spesa e calcolo saldi: richieste, risposte, errori, idempotenza |

## Architettura in una pagina

```
bootstrap  ──►  adapters/*  ──►  application  ──►  domain
   │                                  │              (solo JDK)
   │                                  └── porte in ingresso (use case)
   └── unico modulo che conosce tutti gli altri     e in uscita (repository, eventi, ...)
```

La regola di dipendenza è imposta dal **multi-modulo Maven**, non dalla disciplina: il modulo
`domain` non dichiara alcuna dipendenza di produzione, quindi importare Spring o JPA al suo
interno non compila. Sei regole **ArchUnit** in CI coprono ciò che il compilatore non vede
(annotazioni infrastrutturali nel dominio, scorciatoie fra adapter, controller che parlano
direttamente ai repository).

### Le decisioni che contano

| Decisione | Scelta | Perché |
|---|---|---|
| Modello dei saldi | Ledger append-only, **saldi derivati** | Un campo `balance` da mantenere allineato è la prima causa di errori contabili silenziosi |
| Denaro | `Money` = `BigDecimal` + valuta, scala per valuta; JSON con `amount` **stringa** | I numeri JSON sono double in Dart e JavaScript: 0.1 + 0.2 ≠ 0.3 |
| Arrotondamento | `Money.allocate()`, resto maggiore, ordinamento stabile | Somma delle quote sempre uguale al totale, risultato riproducibile |
| Multi-valuta | Saldi e semplificazione **per valuta**, mai conversioni implicite | Compensare valute significa imporre un cambio che nessuno ha concordato |
| Semplificazione debiti | Greedy max-creditore/max-debitore, O(n log n), ≤ n−1 transazioni | Il minimo assoluto è NP-hard: si usa un'euristica, come fa Splitwise |
| Scritture API | `Idempotency-Key` obbligatoria, replay della risposta | Rende sicuro il retry di un client mobile su rete instabile |
| Aggiornamenti | `ETag` + `If-Match` → 412 | Due modifiche concorrenti non si sovrascrivono in silenzio |
| Transazioni | Porta `TransactionRunner` | Il confine è deciso dal caso d'uso senza portare `@Transactional` nel modulo application |
| Eventi | Outbox transazionale | Nessuna notifica per una spesa annullata dal rollback, nessuna spesa senza evento |
| Persistenza | PostgreSQL + Flyway, `ddl-auto: validate` | Migrazioni versionate, mai DDL generato a runtime |
| Utenti invitati | Account **fantasma** rivendicabile alla registrazione | Senza, non si può creare un gruppo con amici non ancora iscritti |
| Pagamento in eccesso | Ammesso, con warning nella risposta | Come Splitwise: genera un credito inverso invece di bloccare un caso legittimo |

## Test

```bash
cd splitwise-backend
mvn verify                                   # tutto
mvn -pl :domain test                         # solo dominio, nessuna infrastruttura
mvn -pl :bootstrap test                      # ArchUnit + end-to-end HTTP
```

| Livello | Cosa verifica |
|---|---|
| `domain` (47) | Aritmetica monetaria, 5 strategie di split, invarianti della spesa, saldi, semplificazione. Include due test property-style a seed fisso: *la somma delle quote è sempre il totale* e *la semplificazione non altera i saldi netti* |
| `application` (8) | Flusso completo con adapter in memoria: nessun database, nessun Spring |
| `bootstrap` (19) | 6 regole architetturali, 11 test end-to-end sull'API HTTP reale, 2 su PostgreSQL via Testcontainers |

## Prossimi passi

1. Conversione valute con snapshot del tasso (porta `ExchangeRateProvider`, modulo già previsto).
2. Spese ricorrenti, commenti, allegati scontrino, export CSV, ricerca e grafici.
3. Mobile: client generato da OpenAPI, cache `drift` e coda mutazioni per l'offline completo,
   notifiche push con deep link.
4. CI: pipeline con `mvn verify` (Testcontainers attivi) e `flutter test`.

## Fonti dell'analisi funzionale

- [Splitwise](https://www.splitwise.com/) · [Splitwise Pro](https://www.splitwise.com/pro)
- [What is Simplify Debts?](https://kb.splitwise.com/balances-and-expenses/what-is-simplify-debts)
- [How do I use Splitwise?](https://splitwise.uservoice.com/knowledgebase/articles/1088920-how-do-i-use-splitwise)
- [App Store](https://apps.apple.com/us/app/splitwise/id458023433) · [Google Play](https://play.google.com/store/apps/details?id=com.Splitwise.SplitwiseMobile)
- [Algorithm Behind Splitwise's Debt Simplification Feature](https://medium.com/@mithunmk93/algorithm-behind-splitwises-debt-simplification-feature-8ac485e97688)
- [Export delle transazioni in CSV](https://feedback.splitwise.com/knowledgebase/articles/88333-how-do-i-export-my-transactions-to-a-spreadsheet-o)
