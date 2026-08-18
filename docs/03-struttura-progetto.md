# 3. Struttura del progetto

## 3.1 Backend — Spring Boot, architettura esagonale

### 3.1.1 Decisione strutturale: multi-modulo Maven

L'architettura esagonale espressa **solo con i package** degrada nel giro di poche sprint: nulla
impedisce a uno sviluppatore di importare `jakarta.persistence` dentro il dominio. Adottiamo quindi
un **multi-modulo Maven**, in cui la regola di dipendenza è imposta dal compilatore:

```
bootstrap  ──►  adapters/*  ──►  application  ──►  domain
                                      │                ▲
                                      └────────────────┘
                    (le porte vivono in application, il dominio non dipende da nulla)
```

| Modulo | Dipende da | Può usare |
|---|---|---|
| `domain` | *nulla* | solo JDK |
| `application` | `domain` | JDK (+ `jakarta.inject`/annotazioni opzionali) |
| `adapter-rest` | `application` | Spring Web, Jackson, springdoc |
| `adapter-persistence` | `application` | Spring Data JPA, Flyway |
| `adapter-notification` | `application` | FCM, SMTP |
| `adapter-exchange-rate` | `application` | Spring `RestClient` |
| `bootstrap` | tutti | Spring Boot, configurazione, wiring |

A rinforzo, in `bootstrap/src/test` un test **ArchUnit** che fallisce la build se il dominio
importa Spring/JPA o se un adapter viene invocato direttamente da un altro adapter.

> Alternativa accettabile su team piccolo: modulo singolo con package `domain/application/adapter`
> + ArchUnit. Il costo di partire multi-modulo è però una manciata di `pom.xml`, e la disciplina
> che regala è permanente. **Raccomandazione: multi-modulo.**

### 3.1.2 Albero dei sorgenti

```
splitwise-backend/
├── pom.xml                                   # parent POM (packaging pom, dependencyManagement)
├── Dockerfile                                # multi-stage (vedi §3.3)
├── docker-compose.yml
├── .dockerignore
│
├── domain/
│   └── src/main/java/com/splitwise/domain/
│       ├── shared/
│       │   ├── Money.java                    # VO: BigDecimal + CurrencyCode, allocate()
│       │   ├── CurrencyCode.java
│       │   ├── ExchangeRate.java
│       │   ├── DomainEvent.java
│       │   └── exception/DomainException.java + sottoclassi
│       ├── user/
│       │   ├── User.java                     # AR
│       │   ├── UserId.java  Email.java  UserStatus.java
│       │   └── event/UserInvited.java
│       ├── group/
│       │   ├── Group.java                    # AR
│       │   ├── GroupId.java  GroupMember.java  GroupRole.java  GroupType.java
│       │   ├── SplitRule.java
│       │   └── event/GroupCreated.java  MemberAdded.java  MemberRemoved.java
│       ├── ledger/
│       │   ├── Expense.java                  # AR
│       │   ├── ExpenseId.java  Payer.java  Share.java  ShareInput.java
│       │   ├── SplitStrategy.java  ExpenseCategory.java  ExpenseRevision.java
│       │   ├── Settlement.java               # AR
│       │   ├── SettlementId.java  SettlementMethod.java
│       │   ├── LedgerEntry.java              # astrazione comune Expense/Settlement
│       │   └── event/ExpenseCreated.java  ExpenseUpdated.java  ...
│       ├── balance/
│       │   ├── Balance.java  CurrencyBalances.java  DebtEdge.java
│       │   └── service/
│       │       ├── BalanceCalculator.java
│       │       └── DebtSimplifier.java
│       └── split/
│           ├── SplitCalculator.java          # facade sulle strategie
│           └── strategy/
│               ├── EqualSplitStrategy.java
│               ├── ExactAmountSplitStrategy.java
│               ├── PercentageSplitStrategy.java
│               ├── SharesSplitStrategy.java
│               └── AdjustmentSplitStrategy.java
│
├── application/
│   └── src/main/java/com/splitwise/application/
│       ├── port/
│       │   ├── in/                           # USE CASE (driving ports)
│       │   │   ├── expense/CreateExpenseUseCase.java  CreateExpenseCommand.java
│       │   │   │           UpdateExpenseUseCase.java  DeleteExpenseUseCase.java
│       │   │   │           GetExpenseUseCase.java     ListGroupExpensesUseCase.java
│       │   │   ├── settlement/RecordSettlementUseCase.java  DeleteSettlementUseCase.java
│       │   │   ├── balance/GetGroupBalancesUseCase.java  GetSimplifiedDebtsUseCase.java
│       │   │   │           GetUserDashboardUseCase.java
│       │   │   ├── group/CreateGroupUseCase.java  AddMemberUseCase.java  ...
│       │   │   ├── user/RegisterUserUseCase.java  AuthenticateUserUseCase.java  ...
│       │   │   └── activity/GetActivityFeedUseCase.java
│       │   └── out/                          # DRIVEN PORTS
│       │       ├── persistence/ExpenseRepository.java  SettlementRepository.java
│       │       │                GroupRepository.java   UserRepository.java
│       │       │                LedgerQueryPort.java   ActivityFeedRepository.java
│       │       ├── event/DomainEventPublisher.java
│       │       ├── notification/NotificationPort.java
│       │       ├── fx/ExchangeRateProvider.java
│       │       ├── storage/AttachmentStoragePort.java
│       │       └── system/ClockPort.java  IdGenerator.java  IdempotencyStore.java
│       ├── service/                          # implementazioni dei use case
│       │   ├── expense/CreateExpenseService.java  UpdateExpenseService.java  ...
│       │   ├── settlement/RecordSettlementService.java
│       │   ├── balance/GetGroupBalancesService.java  GetSimplifiedDebtsService.java
│       │   ├── group/...      user/...       activity/...
│       ├── dto/                              # DTO applicativi (NON DTO HTTP)
│       │   ├── ExpenseView.java  BalanceView.java  SettlementSuggestionView.java  ...
│       └── common/UseCase.java  Transactional.java (annotazione neutra)  PageRequest.java
│
├── adapters/
│   ├── adapter-rest/
│   │   └── src/main/java/com/splitwise/adapter/rest/
│   │       ├── ExpenseController.java  BalanceController.java  GroupController.java
│   │       ├── SettlementController.java  AuthController.java  UserController.java
│   │       ├── dto/CreateExpenseRequest.java  ExpenseResponse.java  MoneyDto.java
│   │       │        GroupBalancesResponse.java  SettlementSuggestionResponse.java
│   │       ├── mapper/ExpenseRestMapper.java    # DTO HTTP  <->  command/view applicativi
│   │       ├── error/GlobalExceptionHandler.java  ProblemDetailFactory.java   # RFC 9457
│   │       ├── idempotency/IdempotencyFilter.java
│   │       └── security/JwtAuthenticationFilter.java  CurrentUserArgumentResolver.java
│   │
│   ├── adapter-persistence/
│   │   └── src/main/java/com/splitwise/adapter/persistence/
│   │       ├── entity/ExpenseEntity.java  ExpensePayerEntity.java  ExpenseSplitEntity.java
│   │       │          GroupEntity.java  GroupMemberEntity.java  UserEntity.java
│   │       │          SettlementEntity.java  OutboxEventEntity.java  ...
│   │       ├── repository/ExpenseJpaRepository.java (Spring Data)  ...
│   │       ├── adapter/ExpensePersistenceAdapter.java   # implementa ExpenseRepository
│   │       │           LedgerQueryAdapter.java          # query aggregata per i saldi
│   │       ├── mapper/ExpensePersistenceMapper.java     # entity <-> aggregato
│   │       └── outbox/OutboxPublisher.java
│   │       └── src/main/resources/db/migration/V1__baseline.sql ... (Flyway)
│   │
│   ├── adapter-security/         # hashing password (BCrypt) + emissione/verifica JWT
│   ├── adapter-notification/     # FCM/APNs + email
│   ├── adapter-exchange-rate/    # client HTTP tassi di cambio + cache          [P1]
│   └── adapter-storage/          # S3/MinIO per allegati                        [P1]
│
└── bootstrap/
    └── src/main/java/com/splitwise/
        ├── SplitwiseApplication.java
        └── config/BeanConfiguration.java     # wiring esplicito dei use case
                    SecurityConfig.java  JacksonConfig.java  OpenApiConfig.java
    └── src/main/resources/application.yml  application-docker.yml
    └── src/test/java/com/splitwise/architecture/HexagonalArchitectureTest.java  # ArchUnit
```

### 3.1.3 Convenzioni non negoziabili

1. **Il dominio non ha annotazioni framework.** Le implementazioni dei use case in `application`
   sono POJO; la registrazione come bean avviene in `bootstrap/config/BeanConfiguration.java`
   (`@Bean CreateExpenseUseCase createExpense(...) { return new CreateExpenseService(...); }`).
   Costa qualche riga in più e mantiene `application` framework-agnostico e istanziabile nei test con `new`.
2. **Tre famiglie di DTO distinte**: request/response HTTP (adapter-rest), command/view
   (application), aggregati (domain). Il mapping è esplicito. Nessun aggregato serializzato in HTTP.
3. **La transazione vive nel use case**, mai nel controller e mai nel repository.
4. **Test**: `domain` → unit test puri e test property-style a seed fisso sull'aritmetica delle quote;
   `application` → unit test con porte mockate; `adapter-persistence` → Testcontainers su PostgreSQL
   reale; `bootstrap` → test end-to-end via `MockMvc`/`RestAssured` + Testcontainers.

---

## 3.2 App Mobile — stack raccomandato

### 3.2.1 Raccomandazione: **Flutter** (Dart 3, Material 3)

| Criterio | Flutter | React Native |
|---|---|---|
| Velocità di arrivo all'MVP su 2 piattaforme | ⭐ Rendering proprietario: 1 UI, 0 divergenze iOS/Android | Buona, ma più divergenze e più tempo su liste/form complessi |
| UI ricca di form, liste, importi, tastierini | ⭐ Widget set completo out-of-the-box | Dipende da librerie di terze parti |
| Offline-first (requisito reale di Splitwise) | ⭐ `drift` (SQLite tipizzato, reattivo) è il migliore della categoria | WatermelonDB/SQLite, integrazione più artigianale |
| Client API generato da OpenAPI | ⭐ `openapi-generator` (dio) → modelli tipizzati + `freezed` | `openapi-typescript` + orval, buono |
| Performance percepita | ⭐ Compilato AOT, niente bridge | Ottima con la New Architecture, ma più variabile |
| Ecosistema/assunzioni del team | Serve Dart | ⭐ Se il team è già TypeScript/React, riuso immediato |
| OTA update / code push | Limitato dalle policy store | ⭐ Expo EAS Update |
| Riuso con una futura web app | Flutter Web è possibile ma non ideale per SEO/marketing | ⭐ Riuso reale della logica con React web |

**Regola di decisione:** se il team ha già competenza React/TypeScript forte o prevede a breve una
web app che condivide la logica → **React Native + Expo**. In tutti gli altri casi, per questo
dominio (form finanziari, liste dense, offline, due piattaforme identiche) → **Flutter**.

### 3.2.2 Stack Flutter proposto

| Ambito | Scelta | Motivazione |
|---|---|---|
| State management | **Riverpod 2** (code-gen) | testabile, senza `BuildContext`, ottimo per stato asincrono |
| Modelli/immutabilità | **freezed** + **json_serializable** | union type per gli stati, `copyWith` gratuito |
| HTTP | **dio** + interceptor (auth, retry, `Idempotency-Key`) | |
| Client API | **openapi-generator** dallo spec del backend | contratto unico, zero drift. *In MVP i modelli sono scritti a mano: il progetto resta compilabile senza un passaggio di code generation. La sostituzione col client generato è il primo intervento previsto una volta congelato lo spec.* |
| DB locale | **drift** (SQLite) | cache offline + coda mutazioni |
| Navigazione | **go_router** | deep link per inviti e notifiche |
| Auth storage | **flutter_secure_storage** | refresh token in Keychain/Keystore |
| Push | **firebase_messaging** | FCM su Android, APNs via FCM su iOS |
| i18n / valute | **intl** (`NumberFormat.currency`) | formattazione per locale |
| Test | `flutter_test`, `mocktail`, `integration_test` | |
| CI/CD | GitHub Actions + **Fastlane** / Codemagic | |

### 3.2.3 Struttura cartelle mobile (feature-first, clean architecture)

```
splitwise-mobile/
├── pubspec.yaml
├── openapi/splitwise.yaml                 # spec scaricato dal backend (contract-first)
├── build.yaml
└── lib/
    ├── main.dart
    ├── app/
    │   ├── app.dart                       # MaterialApp.router, tema, locale
    │   ├── router.dart                    # go_router + guardie di autenticazione
    │   └── di.dart                        # provider Riverpod radice
    ├── core/
    │   ├── api/                           # client generato + interceptor
    │   │   ├── generated/                 # NON editare a mano
    │   │   ├── dio_client.dart
    │   │   ├── auth_interceptor.dart      # bearer + refresh automatico
    │   │   ├── idempotency_interceptor.dart
    │   │   └── problem_detail.dart        # parsing errori RFC 9457
    │   ├── db/                            # drift: tabelle, DAO, migrazioni
    │   ├── sync/
    │   │   ├── mutation_queue.dart        # scritture offline in coda
    │   │   └── sync_service.dart          # replay idempotente alla riconnessione
    │   ├── money/money.dart               # Decimal + formattazione valuta
    │   ├── error/                         # mapping errori -> messaggi utente
    │   └── theme/
    ├── features/
    │   ├── auth/          {data, domain, presentation}
    │   ├── dashboard/     # "ti devono / devi", elenco gruppi e amici
    │   ├── groups/        # lista, dettaglio, membri, impostazioni, inviti
    │   ├── expenses/
    │   │   ├── data/expense_repository.dart
    │   │   ├── domain/split_calculator.dart   # anteprima locale delle quote
    │   │   └── presentation/
    │   │       ├── expense_list_page.dart
    │   │       ├── expense_form_page.dart
    │   │       └── widgets/split_editor.dart  # equal/exact/%/shares
    │   ├── balances/      # saldi + "semplifica debiti"
    │   ├── settlements/   # flusso settle up
    │   ├── activity/      # feed
    │   └── settings/
    └── l10n/  (it, en)
```

> Nota: `expenses/domain/split_calculator.dart` **duplica volutamente** la logica di split lato
> client per dare feedback immediato nel form. La **verità resta il backend**: il client mostra
> un'anteprima, il server ricalcola e valida. Da coprire con gli stessi casi di test del backend.

---

## 3.3 Containerizzazione

### 3.3.1 `Dockerfile` multi-stage (JRE 21, layered jar, non-root)

```dockerfile
# syntax=docker/dockerfile:1.7

########## Stage 1 — build ##########
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# 1) solo i POM: la cache delle dipendenze si invalida solo quando cambiano davvero
COPY pom.xml .
COPY domain/pom.xml               domain/
COPY application/pom.xml          application/
COPY adapters/adapter-rest/pom.xml            adapters/adapter-rest/
COPY adapters/adapter-persistence/pom.xml     adapters/adapter-persistence/
COPY adapters/adapter-notification/pom.xml    adapters/adapter-notification/
COPY adapters/adapter-exchange-rate/pom.xml   adapters/adapter-exchange-rate/
COPY bootstrap/pom.xml            bootstrap/
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline

# 2) sorgenti e build
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests clean package

########## Stage 2 — estrazione dei layer ##########
FROM eclipse-temurin:21-jre-alpine AS extract
WORKDIR /app
COPY --from=build /workspace/bootstrap/target/*.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --destination extracted

########## Stage 3 — runtime ##########
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S -G app app \
 && apk add --no-cache curl
WORKDIR /app

# ordine dal layer meno volatile al più volatile: cambia solo l'ultimo a ogni deploy
COPY --from=extract --chown=app:app /app/extracted/dependencies/          ./
COPY --from=extract --chown=app:app /app/extracted/spring-boot-loader/    ./
COPY --from=extract --chown=app:app /app/extracted/snapshot-dependencies/ ./
COPY --from=extract --chown=app:app /app/extracted/application/           ./

USER app
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError \
                       -Djava.security.egd=file:/dev/./urandom"
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD curl -fsS http://localhost:8080/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
```

Punti chiave: cache Maven separata dai sorgenti, **layered jar** (le dipendenze non si ricopiano a
ogni build), immagine finale JRE-only, utente non-root, heap dimensionato sui limiti del container,
healthcheck sull'endpoint di readiness. Immagine risultante ≈ 220–260 MB (riducibile con `jlink`
a un runtime custom se serve).

### 3.3.2 `docker-compose.yml`

```yaml
name: splitwise

services:
  db:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: splitwise
      POSTGRES_USER: splitwise
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD:-splitwise}
    volumes:
      - pgdata:/var/lib/postgresql/data
    ports: ["5432:5432"]                     # solo per sviluppo locale
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U splitwise -d splitwise"]
      interval: 5s
      timeout: 3s
      retries: 10

  api:
    build:
      context: .
      dockerfile: Dockerfile
    depends_on:
      db:
        condition: service_healthy
    environment:
      SPRING_PROFILES_ACTIVE: docker
      SPRING_DATASOURCE_URL: jdbc:postgresql://db:5432/splitwise
      SPRING_DATASOURCE_USERNAME: splitwise
      SPRING_DATASOURCE_PASSWORD: ${POSTGRES_PASSWORD:-splitwise}
      SPRING_JPA_HIBERNATE_DDL_AUTO: validate
      SPLITWISE_JWT_SECRET: ${JWT_SECRET:-dev-secret-change-me-in-production-256bit}
    ports: ["8080:8080"]
    healthcheck:
      test: ["CMD", "curl", "-fsS", "http://localhost:8080/actuator/health/readiness"]
      interval: 15s
      timeout: 3s
      retries: 5
      start_period: 40s

  # opzionali per lo sviluppo
  mailhog:                                   # cattura le email transazionali
    image: axllent/mailpit
    ports: ["8025:8025"]
    profiles: ["dev"]

  adminer:
    image: adminer
    ports: ["8081:8080"]
    profiles: ["dev"]

volumes:
  pgdata:
```

Schema gestito da **Flyway** (`ddl-auto: validate` in ogni ambiente: nessuna generazione automatica
di DDL, migrazioni versionate e revisionabili).
