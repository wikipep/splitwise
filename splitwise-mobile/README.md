# App mobile

Client Flutter (iOS + Android) del backend di gestione spese condivise.

## Avvio

```bash
flutter pub get

# Emulatore Android verso il backend sull'host
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080/api/v1

# Simulatore iOS o dispositivo sulla stessa rete
flutter run --dart-define=API_BASE_URL=http://localhost:8080/api/v1

flutter test
```

L'indirizzo del backend arriva da `--dart-define`: non e' compilato nel codice, cosi' cambiare
ambiente non richiede una modifica ai sorgenti.

## Struttura

```
lib/
├── main.dart
├── app/            app.dart (tema, locale), router.dart (go_router + guardia di sessione)
├── core/
│   ├── api/        client Dio, interceptor (auth con refresh, idempotenza), errori RFC 9457
│   ├── money/      Money in unita' minori + ripartizione col resto maggiore
│   ├── storage/    token nel Keychain / Keystore
│   └── providers.dart   grafo delle dipendenze e stato di sessione (Riverpod)
├── data/           modelli di trasporto e repository
└── features/
    ├── auth/         accesso e registrazione
    ├── dashboard/    "ti devono / devi", gruppi e persone
    ├── groups/       creazione gruppo con inviti, dettaglio con spese e saldi
    ├── expenses/     form spesa con anteprima delle quote
    ├── settlements/  saldo dei conti dai pagamenti suggeriti
    └── common/       widget condivisi
```

## Tre scelte che vale la pena conoscere

**Gli importi non sono `double`.** `Money` tiene il valore in unita' minori dentro un intero e
conosce i decimali della valuta (JPY 0, EUR 2, KWD 3). Il tipo `double` di Dart e' IEEE-754: con
gli euro non rappresenta esattamente i decimali, e un saldo calcolato cosi' si scosta da quello
del server. In un'app di conti condivisi e' l'errore piu' visibile che esista.

**La chiave di idempotenza nasce sul dispositivo.** Viene generata all'apertura del form spesa e
riusata da ogni tentativo di invio. Una rete instabile puo' far arrivare la stessa richiesta piu'
volte senza che venga creata piu' di una spesa.

**L'anteprima delle quote e' solo un'anteprima.** `SplitPreview` riproduce l'algoritmo del
server, resto maggiore compreso, per dare riscontro immediato mentre si compila il form. La quota
che vale e' quella nella risposta del backend. E' l'unica logica duplicata del progetto: sta
sotto gli stessi casi di test del server, e va tenuta allineata.

## Prossimi passi

- Sostituire i modelli scritti a mano con il client generato da `openapi/splitwise.yaml`
  (`openapi-generator`, generatore `dart-dio`): il contratto resta uno solo.
- Cache locale con `drift` e coda delle mutazioni per l'uso offline completo.
- Notifiche push (`firebase_messaging`) con deep link alle rotte gia' predisposte.
