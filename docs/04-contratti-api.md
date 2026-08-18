# 4. Contratti API REST — Creazione Spesa e Calcolo dei Saldi

Contratto **ponte fra App Mobile e Backend** per il primo caso d'uso end-to-end.
Approccio **contract-first**: questo documento diventa `openapi/splitwise.yaml`, da cui si genera
il client Dart e i test di contratto del backend.

---

## 4.1 Convenzioni trasversali

| Aspetto | Scelta |
|---|---|
| Base URL | `https://api.splitwise.local/api/v1` — versione nel path |
| Auth | `Authorization: Bearer <JWT>`; access token 15 min, refresh 30 gg |
| Content type | `application/json; charset=utf-8` |
| Errori | **RFC 9457** `application/problem+json` |
| Date | `date` = `YYYY-MM-DD` (data economica); timestamp = ISO-8601 UTC (`2026-08-18T10:15:30Z`) |
| Id | UUIDv7 in formato stringa (ordinabili nel tempo → indici B-tree efficienti) |
| **Denaro** | **oggetto** `{"amount": "45.00", "currency": "EUR"}` — `amount` è **stringa decimale**, mai float (i JSON number in Dart/JS sono IEEE-754: 0.1+0.2 ≠ 0.3) |
| Idempotenza | header `Idempotency-Key: <uuid>` **obbligatorio** su tutte le POST |
| Concorrenza | `ETag` sulla GET del singolo oggetto, `If-Match` obbligatorio su PUT/PATCH |
| Paginazione | a cursore: `?limit=50&cursor=<opaque>` → `{"items": [...], "nextCursor": "..."}` |
| Naming | risorse plurali, kebab-case nei path, camelCase nei campi JSON |

### Semantica dell'idempotenza
Il server salva `(idempotencyKey, userId, endpoint, hash(body))` con la risposta prodotta.
- Stessa chiave + stesso body → **replay** della risposta originale, header `Idempotency-Replayed: true`, nessun effetto collaterale.
- Stessa chiave + body diverso → `422 idempotency-key-reuse`.
- TTL: 24 ore.

Questo rende sicura la coda offline dell'app mobile: il replay dopo riconnessione non può mai
duplicare una spesa.

---

## 4.2 `POST /groups/{groupId}/expenses` — Creazione spesa

### Richiesta

```http
POST /api/v1/groups/018f2c5e-.../expenses HTTP/1.1
Authorization: Bearer eyJhbGciOi...
Idempotency-Key: 5f0b9a3e-2c41-4d0a-9d0e-7bb0d2f6a911
Content-Type: application/json
```

```json
{
  "description": "Cena Osteria del Porto",
  "total": { "amount": "120.00", "currency": "EUR" },
  "date": "2026-08-17",
  "category": "FOOD_AND_DRINK",
  "notes": "Compleanno di Giulia",
  "payers": [
    { "userId": "018f2c60-aaaa-...", "amount": { "amount": "100.00", "currency": "EUR" } },
    { "userId": "018f2c61-bbbb-...", "amount": { "amount": "20.00",  "currency": "EUR" } }
  ],
  "split": {
    "strategy": "SHARES",
    "participants": [
      { "userId": "018f2c60-aaaa-...", "value": "2" },
      { "userId": "018f2c61-bbbb-...", "value": "1" },
      { "userId": "018f2c62-cccc-...", "value": "1" }
    ]
  }
}
```

#### Il campo `split` per strategia

| `strategy` | Significato di `participants[].value` | Vincolo |
|---|---|---|
| `EQUAL` | assente (basta l'elenco di `userId`) | — |
| `EXACT_AMOUNTS` | importo dovuto (stringa decimale) | Σ = `total.amount` |
| `PERCENTAGE` | percentuale (`"33.34"`) | Σ = `100` |
| `SHARES` | quote intere (`"2"`) | Σ > 0 |
| `ADJUSTMENT` | supplemento/sconto individuale, anche negativo | resto diviso equamente |

Il server **ricalcola sempre** le quote a partire da `strategy` + `value`: il client non invia mai
gli importi già risolti (salvo `EXACT_AMOUNTS`), così l'arrotondamento è deciso in un solo punto.

### Risposta `201 Created`

```http
HTTP/1.1 201 Created
Location: /api/v1/expenses/018f2c70-dddd-...
ETag: "1"
```

```json
{
  "id": "018f2c70-dddd-...",
  "groupId": "018f2c5e-...",
  "description": "Cena Osteria del Porto",
  "total": { "amount": "120.00", "currency": "EUR" },
  "date": "2026-08-17",
  "category": "FOOD_AND_DRINK",
  "notes": "Compleanno di Giulia",
  "splitStrategy": "SHARES",
  "payers": [
    { "userId": "018f2c60-aaaa-...", "name": "Marco",  "amount": { "amount": "100.00", "currency": "EUR" } },
    { "userId": "018f2c61-bbbb-...", "name": "Giulia", "amount": { "amount": "20.00",  "currency": "EUR" } }
  ],
  "splits": [
    { "userId": "018f2c60-aaaa-...", "name": "Marco",  "owed": { "amount": "60.00", "currency": "EUR" }, "input": { "kind": "SHARES", "value": "2" } },
    { "userId": "018f2c61-bbbb-...", "name": "Giulia", "owed": { "amount": "30.00", "currency": "EUR" }, "input": { "kind": "SHARES", "value": "1" } },
    { "userId": "018f2c62-cccc-...", "name": "Luca",   "owed": { "amount": "30.00", "currency": "EUR" }, "input": { "kind": "SHARES", "value": "1" } }
  ],
  "netEffect": [
    { "userId": "018f2c60-aaaa-...", "amount": { "amount": "40.00",  "currency": "EUR" } },
    { "userId": "018f2c61-bbbb-...", "amount": { "amount": "-10.00", "currency": "EUR" } },
    { "userId": "018f2c62-cccc-...", "amount": { "amount": "-30.00", "currency": "EUR" } }
  ],
  "version": 1,
  "createdBy": "018f2c60-aaaa-...",
  "createdAt": "2026-08-18T09:12:44Z",
  "deleted": false
}
```

> `netEffect` (pagato − dovuto per ciascuno) è calcolato dal dominio e restituito nella stessa
> risposta: consente all'app di aggiornare i saldi in lista **senza una seconda chiamata**.

### Errori

| HTTP | `type` | Quando |
|---|---|---|
| 400 | `validation-error` | payload malformato, campi mancanti |
| 401 | `unauthorized` | token assente/scaduto |
| 403 | `not-a-group-member` | il chiamante non appartiene al gruppo |
| 404 | `group-not-found` | |
| 409 | `idempotency-in-progress` | richiesta identica in corso |
| 422 | `payers-sum-mismatch` | Σ pagato ≠ totale |
| 422 | `splits-sum-mismatch` | Σ quote ≠ totale (per `EXACT_AMOUNTS`) |
| 422 | `percentage-sum-invalid` | Σ percentuali ≠ 100 |
| 422 | `currency-mismatch` | valute miste nella stessa spesa |
| 422 | `participant-not-in-group` | un `userId` non è membro |
| 422 | `idempotency-key-reuse` | stessa chiave, body diverso |

```json
{
  "type": "https://api.splitwise.local/problems/splits-sum-mismatch",
  "title": "La somma delle quote non corrisponde al totale",
  "status": 422,
  "detail": "Totale 120.00 EUR, somma delle quote 119.99 EUR",
  "instance": "/api/v1/groups/018f2c5e-.../expenses",
  "traceId": "00-4bf92f35-00f067aa0ba902b7-01",
  "errors": [
    { "field": "split.participants[2].value", "code": "SPLITS_SUM_MISMATCH" }
  ]
}
```

### Altri endpoint della risorsa

| Metodo | Path | Note |
|---|---|---|
| `GET` | `/expenses/{id}` | restituisce `ETag` |
| `PUT` | `/expenses/{id}` | richiede `If-Match: "<version>"` → `412 Precondition Failed` se stale |
| `DELETE` | `/expenses/{id}` | soft delete → `204` |
| `POST` | `/expenses/{id}/restore` | ripristino |
| `GET` | `/groups/{groupId}/expenses?limit=&cursor=&from=&to=&category=&userId=` | lista paginata |
| `GET` | `/expenses/{id}/revisions` | storico modifiche |

---

## 4.3 `GET /groups/{groupId}/balances` — Calcolo dei saldi

```http
GET /api/v1/groups/018f2c5e-.../balances HTTP/1.1
Authorization: Bearer ...
```

Query param opzionale `?view=net|pairwise|both` (default `both`).

### Risposta `200 OK`

```json
{
  "groupId": "018f2c5e-...",
  "simplifyDebts": true,
  "calculatedAt": "2026-08-18T09:15:02Z",
  "currencies": [
    {
      "currency": "EUR",
      "net": [
        { "userId": "018f2c60-aaaa-...", "name": "Marco",  "amount": { "amount": "40.00",  "currency": "EUR" } },
        { "userId": "018f2c61-bbbb-...", "name": "Giulia", "amount": { "amount": "-10.00", "currency": "EUR" } },
        { "userId": "018f2c62-cccc-...", "name": "Luca",   "amount": { "amount": "-30.00", "currency": "EUR" } }
      ],
      "pairwise": [
        { "from": "018f2c61-bbbb-...", "to": "018f2c60-aaaa-...", "amount": { "amount": "10.00", "currency": "EUR" } },
        { "from": "018f2c62-cccc-...", "to": "018f2c60-aaaa-...", "amount": { "amount": "30.00", "currency": "EUR" } }
      ]
    },
    {
      "currency": "USD",
      "net": [ { "userId": "018f2c60-aaaa-...", "name": "Marco", "amount": { "amount": "0.00", "currency": "USD" } } ],
      "pairwise": []
    }
  ],
  "viewerSummary": {
    "018f2c60-aaaa-...": [ { "amount": "40.00", "currency": "EUR" } ]
  }
}
```

Regole del contratto:
- **una sezione per valuta**, mai un totale cross-valuta (comportamento Splitwise);
- `Σ net == 0` per ogni valuta — invariante verificabile dal client;
- importo **positivo = a credito**, negativo = a debito;
- `viewerSummary` è la posizione dell'utente autenticato, pronta per l'header della schermata.

### `GET /groups/{groupId}/settlements/suggested` — debiti semplificati

```json
{
  "groupId": "018f2c5e-...",
  "algorithm": "GREEDY_MAX_FLOW_HEURISTIC",
  "generatedAt": "2026-08-18T09:15:02Z",
  "byCurrency": [
    {
      "currency": "EUR",
      "transactions": [
        { "from": "018f2c62-cccc-...", "fromName": "Luca",   "to": "018f2c60-aaaa-...", "toName": "Marco", "amount": { "amount": "30.00", "currency": "EUR" } },
        { "from": "018f2c61-bbbb-...", "fromName": "Giulia", "to": "018f2c60-aaaa-...", "toName": "Marco", "amount": { "amount": "10.00", "currency": "EUR" } }
      ],
      "transactionCountBefore": 2,
      "transactionCountAfter": 2
    }
  ]
}
```

### `GET /users/me/dashboard` — saldo aggregato dell'utente

```json
{
  "totals": {
    "youAreOwed":  [ { "amount": "40.00", "currency": "EUR" } ],
    "youOwe":      [ { "amount": "15.00", "currency": "USD" } ]
  },
  "groups": [
    { "groupId": "018f2c5e-...", "name": "Viaggio Lisbona",
      "yourBalance": [ { "amount": "40.00", "currency": "EUR" } ] }
  ],
  "friends": [
    { "userId": "018f2c61-bbbb-...", "name": "Giulia",
      "balance": [ { "amount": "10.00", "currency": "EUR" } ] }
  ]
}
```

---

## 4.4 `POST /groups/{groupId}/settlements` — Settle up

```json
{
  "fromUserId": "018f2c62-cccc-...",
  "toUserId":   "018f2c60-aaaa-...",
  "amount":     { "amount": "30.00", "currency": "EUR" },
  "date":       "2026-08-18",
  "method":     "BANK_TRANSFER",
  "notes":      "Bonifico"
}
```

`201 Created` con l'oggetto rimborso e i **saldi aggiornati** del gruppo in coda alla risposta
(`"balancesAfter": { ... }`), per evitare il round-trip aggiuntivo dell'app.

Errori specifici: `422 self-settlement` (from == to), `422 settlement-exceeds-balance`
(configurabile: Splitwise consente il pagamento in eccesso, che genera un credito inverso —
in MVP lo **permettiamo** e restituiamo un warning nel corpo).

---

## 4.5 Flusso end-to-end (mobile ⇄ backend)

```
App                                   API                              DB
 │  POST /groups/{id}/expenses                                          │
 │  Idempotency-Key: K ───────────────►│                                │
 │                                     │ 1. authN/authZ (membro?)       │
 │                                     │ 2. IdempotencyStore.check(K)   │
 │                                     │ 3. SplitCalculator → shares    │
 │                                     │ 4. Expense.create() invarianti │
 │                                     │ 5. save + outbox event ───────►│ (una sola TX)
 │  ◄── 201 + netEffect ───────────────│                                │
 │                                     │ 6. OutboxPublisher → push/feed │
 │  GET /groups/{id}/balances ────────►│                                │
 │                                     │ LedgerQueryPort (SUM aggregata)│
 │  ◄── 200 saldi per valuta ──────────│                                │
 │  GET .../settlements/suggested ────►│ DebtSimplifier (per valuta)    │
 │  ◄── 200 transazioni minime ────────│                                │
 │  POST .../settlements ─────────────►│ → 201 + balancesAfter          │
```

---

## 4.6 Endpoint MVP completi (mappa di riferimento)

```
POST   /api/v1/auth/register              POST /api/v1/auth/login
POST   /api/v1/auth/refresh               POST /api/v1/auth/logout
GET    /api/v1/users/me                   PATCH /api/v1/users/me
GET    /api/v1/users/me/dashboard

POST   /api/v1/groups                     GET  /api/v1/groups
GET    /api/v1/groups/{id}                PATCH /api/v1/groups/{id}
POST   /api/v1/groups/{id}/members        DELETE /api/v1/groups/{id}/members/{userId}
POST   /api/v1/groups/{id}/invitations    POST /api/v1/invitations/{token}/accept

POST   /api/v1/groups/{id}/expenses       GET  /api/v1/groups/{id}/expenses
GET    /api/v1/expenses/{id}              PUT  /api/v1/expenses/{id}
DELETE /api/v1/expenses/{id}              POST /api/v1/expenses/{id}/restore
GET    /api/v1/expenses/{id}/revisions

GET    /api/v1/groups/{id}/balances
GET    /api/v1/groups/{id}/settlements/suggested
POST   /api/v1/groups/{id}/settlements    DELETE /api/v1/settlements/{id}

GET    /api/v1/activity?groupId=&limit=&cursor=
POST   /api/v1/devices                    # registrazione token push
GET    /actuator/health | /actuator/health/readiness | /v3/api-docs | /swagger-ui
```

---

## 4.7 Note di implementazione per il client mobile

1. **Ogni POST parte dalla coda locale** con una `Idempotency-Key` generata sul dispositivo e
   persistita: il retry dopo crash/riconnessione riusa la stessa chiave.
2. **Optimistic UI**: la spesa appare subito in lista con stato `pending`, sostituita dalla risposta
   del server (che è l'unica fonte di verità sugli arrotondamenti).
3. **Anteprima delle quote lato client** solo indicativa; se differisce dalla risposta server,
   vince il server (e conviene loggare la divergenza: indica un bug in una delle due implementazioni).
4. **`ETag`/`If-Match`** conservati nella cache locale per gestire il `412` con un merge guidato.
5. Il **client è generato** da `openapi/splitwise.yaml`: nessun modello scritto a mano.
