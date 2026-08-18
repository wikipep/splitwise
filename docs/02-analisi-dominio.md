# 2. Analisi del Dominio

Modellazione tactical DDD del core. **Nessuna classe di questo capitolo può dipendere da Spring,
JPA, Jackson o da qualunque libreria infrastrutturale**: il modulo `domain` compila con le sole
librerie standard Java (+ eventuali utility pure come `java.time`).

---

## 2.1 Bounded Context

Un solo bounded context principale in MVP — **Expense Sharing** — con due sotto-domini di supporto:

| Sotto-dominio | Tipo | Contenuto |
|---|---|---|
| **Ledger & Balances** | *core* | Spese, rimborsi, quote, saldi, semplificazione debiti |
| **Group & Membership** | *supporting* | Gruppi, membri, inviti, ruoli |
| **Identity** | *generic* | Utenti, credenziali, token (candidato a essere sostituito da Keycloak/Auth0) |
| **Notification** | *generic* | Push, email, activity feed (a valle di eventi di dominio) |

---

## 2.2 Aggregati

### Regola guida
Un aggregato = un confine di consistenza transazionale. Il **saldo non è un aggregato**: è una
*proiezione derivata* dal ledger. Ciò evita il classico anti-pattern del "campo balance" che va
in deriva rispetto ai movimenti.

```
┌──────────────────────┐        ┌──────────────────────┐
│  Group (AR)          │        │  User (AR)           │
│  - id                │        │  - id                │
│  - name, type        │◄──────►│  - name, email       │
│  - defaultCurrency   │ members│  - defaultCurrency   │
│  - simplifyDebts     │        │  - status (ACTIVE/   │
│  - members[]         │        │     GHOST)           │
└──────────┬───────────┘        └──────────────────────┘
           │ 1..N (per riferimento con GroupId, non per composizione)
           ▼
┌────────────────────────────────┐     ┌────────────────────────────┐
│  Expense (AR)                  │     │  Settlement (AR)           │
│  - id, groupId                 │     │  - id, groupId (nullable)  │
│  - description, category, date │     │  - from: UserId            │
│  - total: Money                │     │  - to:   UserId            │
│  - payers:  List<Payer>        │     │  - amount: Money           │
│  - splits:  List<Share>        │     │  - date, method            │
│  - splitStrategy               │     │  - deleted, version        │
│  - version, deleted            │     └────────────────────────────┘
│  - revisions[]                 │
└────────────────────────────────┘
```

`Expense` e `Settlement` sono le due **transazioni del ledger**; entrambe implementano il concetto
comune `LedgerEntry` (chi ha messo denaro, chi ne ha beneficiato).

---

### 2.2.1 `User` (Aggregate Root)

| Campo | Tipo | Note |
|---|---|---|
| `id` | `UserId` (VO, UUIDv7) | |
| `name` | `String` | |
| `email` | `Email` (VO) | univoca, case-insensitive |
| `status` | `UserStatus` | `GHOST` (invitato, mai loggato) / `ACTIVE` / `DEACTIVATED` |
| `defaultCurrency` | `CurrencyCode` (VO) | |
| `locale`, `avatarUrl` | | |

**Invarianti**: email valida e unica; un `GHOST` non ha credenziali; la rivendicazione di un ghost
(`claim`) fonde l'identità mantenendo tutti i riferimenti nelle spese.

### 2.2.2 `Group` (Aggregate Root)

| Campo | Tipo |
|---|---|
| `id` | `GroupId` |
| `name`, `type` | `String`, `GroupType` |
| `defaultCurrency` | `CurrencyCode` |
| `simplifyDebts` | `boolean` |
| `defaultSplit` | `SplitRule` (opzionale, P1) |
| `members` | `List<GroupMember>` (entity interna: `userId`, `role`, `joinedAt`, `leftAt`) |

**Invarianti**
- ≥ 1 membro; almeno un `OWNER`.
- Un utente non può comparire due volte fra i membri attivi.
- `removeMember(userId, balances)` → lancia `MemberHasOutstandingBalanceException` se il saldo del
  membro in una qualunque valuta ≠ 0. *Il saldo viene passato come parametro: il dominio non
  interroga repository.*

### 2.2.3 `Expense` (Aggregate Root)

| Campo | Tipo | Note |
|---|---|---|
| `id` | `ExpenseId` | |
| `groupId` | `GroupId` (nullable) | `null` = spesa 1:1 fra amici |
| `description` | `String` | |
| `total` | `Money` | |
| `payers` | `List<Payer>` | `Payer(userId, Money paid)` |
| `splits` | `List<Share>` | `Share(userId, Money owed, metadata)` |
| `splitStrategy` | `SplitStrategy` | conserva l'*intento* dell'utente, non solo il risultato |
| `date` | `LocalDate` | data economica della spesa |
| `category` | `ExpenseCategory` | |
| `exchangeRateSnapshot` | `ExchangeRate` (nullable) | tasso congelato se valuta ≠ valuta gruppo |
| `createdBy`, `createdAt`, `version`, `deleted` | | |
| `revisions` | `List<ExpenseRevision>` | append-only |

**Invarianti (verificate nel costruttore/factory, non nei service)**

1. `Σ payers.paid == total` — *PayersSumMismatch*
2. `Σ splits.owed == total` — *SplitsSumMismatch*
3. tutti i `Money` hanno la **stessa valuta** di `total` — *CurrencyMismatch*
4. `payers` e `splits` non vuoti, senza utenti duplicati
5. tutti gli utenti coinvolti sono membri del gruppo (verificato dal use case, che possiede il `Group`)
6. `total > 0`
7. nessun `Share` negativo, salvo strategia `ADJUSTMENT` (sconto) che comunque non porta il totale sotto zero

**Comportamenti**: `Expense.create(...)`, `expense.updateWith(command, editorId)` (produce una nuova
`ExpenseRevision` con il diff), `expense.softDelete(actorId)`, `expense.restore(actorId)`,
`expense.netEffectFor(userId) : Money` (= pagato − dovuto).

### 2.2.4 `Settlement` (Aggregate Root)

Rimborso `from → to` di un `Money`, con `method` (`CASH`, `BANK_TRANSFER`, `OTHER`) e data.
Invarianti: `from != to`, importo > 0. Ai fini del calcolo saldi si comporta come una spesa in cui
`from` paga tutto e `to` deve tutto.

---

## 2.3 Value Objects

| VO | Contenuto | Responsabilità |
|---|---|---|
| `Money` | `BigDecimal amount` + `CurrencyCode` | Aritmetica sicura, scala per valuta, `allocate(weights)` con largest-remainder, `plus/minus/negate/isZero/compareTo`. **Immutabile.** |
| `CurrencyCode` | ISO-4217 (`EUR`, `JPY`, `KWD`) | valida il codice, espone `minorUnits` (2 / 0 / 3) |
| `ExchangeRate` | `from`, `to`, `rate`, `asOf` | conversione + snapshot storico |
| `Payer` | `UserId` + `Money paid` | |
| `Share` | `UserId` + `Money owed` + `ShareInput` (percentuale/quote/adjustment originali) | conserva l'input dell'utente per l'editing |
| `SplitStrategy` | enum + parametri | `EQUAL`, `EXACT_AMOUNTS`, `PERCENTAGE`, `SHARES`, `ADJUSTMENT`, `ITEMIZED` (P2) |
| `Balance` | `UserId` + `Money` | positivo = a credito, negativo = a debito |
| `CurrencyBalances` | `Map<CurrencyCode, List<Balance>>` | garantisce che le valute non si mescolino mai |
| `DebtEdge` | `from`, `to`, `Money` | arco del grafo debiti / transazione suggerita |
| `Email`, `UserId`, `GroupId`, `ExpenseId`, `SettlementId` | typed id | eliminano l'ambiguità degli UUID nudi |
| `ExpenseRevision` | `revisionNo`, `actor`, `at`, `changes[]` | edit history |

### `Money.allocate(...)` — la funzione più critica del sistema

```
Input : total = 10,00 € , weights = [1, 1, 1]
Step 1: quota base   = floor(1000 / 3) = 333 centesimi ciascuno
Step 2: resto        = 1000 - 999 = 1 centesimo
Step 3: assegnazione = largest remainder, tie-break su ordinamento stabile (userId)
Output: [3,34 € , 3,33 € , 3,33 €]      Σ == 10,00 €  ✔
```

Regole: mai `double`, mai `HALF_UP` sul singolo elemento (produce ±1 centesimo di deriva),
ordinamento **deterministico** (stessi input → stesso output, indispensabile per i test e per
la riproducibilità in caso di ricalcolo).

---

## 2.4 Domain Services (logica che non appartiene a un singolo aggregato)

### `SplitCalculator`
Traduce `(total, strategy, partecipanti, parametri)` → `List<Share>` con `Σ == total`.
Implementato come **strategy pattern**, una classe per modalità di split; il resto è delegato a
`Money.allocate`. È puro: nessun I/O, testabile con property-based testing
(*invariante: per ogni input valido, la somma delle quote è esattamente il totale*).

### `BalanceCalculator`
`(List<LedgerEntry>) → CurrencyBalances`. Per ogni valuta: `net(u) = Σ pagato(u) − Σ dovuto(u)`.
Proprietà verificabile: `Σ net(u) == 0` per ogni valuta (invariante di chiusura del ledger).

### `DebtSimplifier`
Input: saldi netti di una valuta. Output: insieme minimo (euristicamente) di `DebtEdge`.

```
per ciascuna valuta, indipendentemente:
  creditori = max-heap dei net > 0
  debitori  = max-heap dei |net| < 0
  finché entrambi non vuoti:
      c = creditori.poll(); d = debitori.poll()
      t = min(c.amount, d.amount)
      emetti DebtEdge(d.user -> c.user, t)
      reinserisci il residuo (se > 0) nella rispettiva heap
```

- Complessità **O(n log n)**, transazioni prodotte **≤ n−1**.
- Il minimo assoluto di transazioni è **NP-hard** (riduzione a subset-sum/partition): anche
  Splitwise usa euristiche. La scelta greedy è quella con il miglior rapporto qualità/costo.
- **Pre-pass opzionale** (P1): prima del greedy, azzerare le coppie con saldi esattamente opposti,
  per preservare l'intuizione "pago chi conosco".
- **Mai attraversare le valute** (comportamento identico a Splitwise).
- Se `group.simplifyDebts == false` si restituiscono invece i saldi **pairwise** grezzi, calcolati
  aggregando le posizioni debitore→creditore spesa per spesa.

### `ExpenseDiffCalculator`
Produce l'elenco dei campi cambiati fra due versioni di una spesa, per edit history e activity feed.

---

## 2.5 Eventi di dominio

Costruiti dal caso d'uso a partire dall'aggregato appena salvato e pubblicati via porta
`DomainEventPublisher` (implementata con **outbox transazionale** → nessun evento perso, nessun
evento senza commit). La costruzione nel caso d'uso anziché nell'aggregato è una conseguenza
dell'avere aggregati immutabili: un aggregato che accumula eventi in una lista interna dovrebbe
essere mutabile, e si perderebbe la garanzia più utile del modello.

`ExpenseCreated`, `ExpenseUpdated`, `ExpenseDeleted`, `ExpenseRestored`,
`SettlementRecorded`, `SettlementDeleted`,
`GroupCreated`, `MemberAdded`, `MemberRemoved`, `UserInvited`,
`CommentAdded` (P1), `PaymentReminderRequested` (P1).

Consumatori: activity feed, notifiche push/email, proiezione dei saldi.

---

## 2.6 Casi d'uso (Input Ports)

Un'interfaccia per caso d'uso (ISP), un command/query object per input, un DTO applicativo per output.

### Ledger (core)
| Use case | Firma | Note |
|---|---|---|
| `CreateExpenseUseCase` | `ExpenseView create(CreateExpenseCommand)` | valida membership, calcola split, salva, emette evento |
| `UpdateExpenseUseCase` | `ExpenseView update(UpdateExpenseCommand)` | optimistic locking su `version` |
| `DeleteExpenseUseCase` / `RestoreExpenseUseCase` | | soft delete |
| `GetExpenseUseCase` / `ListGroupExpensesUseCase` | | paginazione a cursore |
| `RecordSettlementUseCase` | `SettlementView record(RecordSettlementCommand)` | |
| `DeleteSettlementUseCase` | | |

### Saldi
| Use case | Note |
|---|---|
| `GetGroupBalancesUseCase` | saldi netti per valuta + pairwise |
| `GetSimplifiedDebtsUseCase` | applica `DebtSimplifier`; rispetta il flag di gruppo |
| `GetUserDashboardUseCase` | aggregato cross-gruppo per la home dell'app |
| `SuggestSettlementAmountUseCase` | "quanto devo a X?" |

### Gruppi & utenti
`CreateGroupUseCase`, `UpdateGroupSettingsUseCase`, `AddMemberUseCase`, `RemoveMemberUseCase`,
`ListUserGroupsUseCase`, `RegisterUserUseCase`, `AuthenticateUserUseCase`, `InviteUserUseCase`,
`ClaimGhostAccountUseCase`.

### Supporto
`GetActivityFeedUseCase`, `AddCommentUseCase` (P1), `ExportGroupExpensesUseCase` (P1),
`ConvertCurrencyUseCase` (P1), `ScanReceiptUseCase` (P2).

---

## 2.7 Porte di uscita (Output Ports) — implementate dagli adapter

| Porta | Responsabilità | Adapter previsto |
|---|---|---|
| `ExpenseRepository` | persistenza aggregato Expense | JPA/PostgreSQL |
| `SettlementRepository` | | JPA/PostgreSQL |
| `GroupRepository` | | JPA/PostgreSQL |
| `UserRepository` | | JPA/PostgreSQL |
| `LedgerQueryPort` | lettura ottimizzata delle voci di ledger per il calcolo saldi | JPA/JdbcTemplate (query aggregata) |
| `ActivityFeedRepository` | append-only | JPA/PostgreSQL |
| `DomainEventPublisher` | pubblicazione eventi | Outbox + Spring `ApplicationEventPublisher` (MVP) → Kafka/RabbitMQ (scala) |
| `NotificationPort` | push + email | FCM/APNs + SMTP/SendGrid |
| `ExchangeRateProvider` | tassi di cambio | client HTTP (es. ECB/openexchangerates) + cache |
| `AttachmentStoragePort` | upload/URL firmati | S3/MinIO |
| `ReceiptScannerPort` (P2) | OCR + itemizzazione | servizio OCR/LLM |
| `IdGenerator`, `ClockPort` | determinismo e testabilità | UUIDv7, `Clock` di sistema |
| `IdempotencyStore` | deduplica delle scritture | tabella dedicata su PostgreSQL |

---

## 2.8 Modello dati relazionale (adapter di persistenza)

> Il modello JPA è **separato** dagli aggregati di dominio: entity dedicate + mapper espliciti.
> Nessuna annotazione JPA sulle classi di dominio — è il punto in cui la maggior parte dei progetti
> "esagonali" fallisce.

```
users(id, name, email UNIQUE, status, default_currency, locale, avatar_url, created_at)
groups(id, name, type, default_currency, simplify_debts, created_by, created_at)
group_members(group_id, user_id, role, joined_at, left_at)          PK(group_id,user_id)
expenses(id, group_id NULL, description, total_amount, total_currency, expense_date,
         category, split_strategy, fx_rate, fx_base_currency, created_by, created_at,
         version, deleted, deleted_at, deleted_by)
expense_payers(expense_id, user_id, amount, currency)               PK(expense_id,user_id)
expense_splits(expense_id, user_id, amount, currency,
               input_kind, input_value)                             PK(expense_id,user_id)
expense_revisions(id, expense_id, revision_no, actor_id, at, diff_json)
settlements(id, group_id NULL, from_user_id, to_user_id, amount, currency, method,
            settled_on, created_by, created_at, version, deleted)
comments(id, expense_id, author_id, body, created_at)               -- P1
activity_events(id, actor_id, group_id, subject_type, subject_id, type, payload_json, at)
outbox_events(id, aggregate_type, aggregate_id, type, payload_json, at, published_at)
idempotency_keys(key, user_id, endpoint, request_hash, response_json, status, created_at)
attachments(id, expense_id, storage_key, content_type, size, uploaded_by, at)   -- P1
fx_rates(base, quote, rate, as_of)                                   -- P1
device_tokens(id, user_id, platform, token, created_at)
```

**Indici chiave**: `expenses(group_id, expense_date DESC)`, `expense_splits(user_id)`,
`expense_payers(user_id)`, `settlements(group_id, settled_on DESC)`,
`activity_events(group_id, at DESC)`, `idempotency_keys(key, user_id) UNIQUE`.

**Strategia di calcolo dei saldi**
- *MVP*: calcolo on-read con una singola query aggregata (`SUM` su `expense_payers` −
  `SUM` su `expense_splits`, ± `settlements`), raggruppata per `(user_id, currency)`.
  Con gruppi di poche centinaia/migliaia di spese è ampiamente sufficiente e **non può andare in deriva**.
- *Scala*: proiezione materializzata `group_member_balance` aggiornata dagli eventi di dominio,
  più un job notturno di riconciliazione che riesegue il calcolo dal ledger e allarma sulle differenze.

---

## 2.9 Casi limite da coprire con test (già identificati)

1. Divisione di 10,00 € fra 3 → nessun centesimo perso, allocazione stabile.
2. Valuta senza decimali (JPY) e con 3 decimali (KWD).
3. Spesa con più pagatori dove un pagatore non è fra i beneficiari.
4. Modifica di una spesa che sposta l'utente A da beneficiario a non-beneficiario → i saldi si aggiornano coerentemente.
5. Rimozione membro con saldo 0 in EUR ma −5 USD → **rifiutata**.
6. Gruppo con spese in 3 valute → 3 insiemi di debiti semplificati indipendenti.
7. Simplify debts su ciclo A→B→C→A → 0 transazioni residue.
8. Doppio invio della stessa POST con la medesima `Idempotency-Key` → una sola spesa creata.
9. Edit concorrente della stessa spesa → il secondo riceve `409 Conflict`.
10. Somma dei saldi netti di un gruppo == 0 per ogni valuta (property test su ledger casuali).
