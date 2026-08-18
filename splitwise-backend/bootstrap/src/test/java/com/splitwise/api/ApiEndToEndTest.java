package com.splitwise.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Percorso completo attraverso l'API HTTP reale: registrazione, gruppo con invitati non
 * registrati, spesa con due pagatori divisa per quote, idempotenza, saldi, transazioni suggerite,
 * rimborso e controllo di concorrenza.
 * <p>
 * E' il test che verifica cio' che i test di dominio e di applicazione non possono vedere:
 * il cablaggio dei bean, la serializzazione del contratto, la sicurezza e i filtri.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("API end-to-end")
class ApiEndToEndTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String accessToken;
    private String marcoId;
    private String giuliaId;
    private String lucaId;
    private String groupId;

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    @BeforeEach
    void registerAndCreateGroup() throws Exception {
        String email = "marco-" + UUID.randomUUID() + "@example.com";

        JsonNode registration = json(mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Marco","email":"%s","password":"password-molto-lunga",
                                 "defaultCurrency":"EUR"}""".formatted(email)))
                .andExpect(status().isCreated())
                .andReturn());

        accessToken = registration.get("accessToken").asText();
        marcoId = registration.get("user").get("id").asText();

        JsonNode group = json(mockMvc.perform(post("/api/v1/groups")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Viaggio Lisbona","type":"TRIP","defaultCurrency":"EUR",
                                 "simplifyDebts":true,
                                 "invites":[{"name":"Giulia","email":"giulia-%s@example.com"},
                                            {"name":"Luca","email":"luca-%s@example.com"}]}"""
                                .formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andReturn());

        groupId = group.get("id").asText();
        giuliaId = memberId(group, "Giulia");
        lucaId = memberId(group, "Luca");
    }

    private String memberId(JsonNode group, String name) {
        for (JsonNode member : group.get("members")) {
            if (member.get("user").get("name").asText().equals(name)) {
                return member.get("user").get("id").asText();
            }
        }
        throw new AssertionError("Membro non trovato: " + name);
    }

    private String createExpenseBody() {
        return """
                {
                  "description": "Cena Osteria del Porto",
                  "notes": "Compleanno di Giulia",
                  "total": { "amount": "120.00", "currency": "EUR" },
                  "date": "2026-08-17",
                  "category": "FOOD_AND_DRINK",
                  "payers": [
                    { "userId": "%s", "amount": { "amount": "100.00", "currency": "EUR" } },
                    { "userId": "%s", "amount": { "amount": "20.00",  "currency": "EUR" } }
                  ],
                  "split": {
                    "strategy": "SHARES",
                    "participants": [
                      { "userId": "%s", "value": "2" },
                      { "userId": "%s", "value": "1" },
                      { "userId": "%s", "value": "1" }
                    ]
                  }
                }
                """.formatted(marcoId, giuliaId, marcoId, giuliaId, lucaId);
    }

    private MvcResult createExpense(String idempotencyKey) throws Exception {
        return mockMvc.perform(post("/api/v1/groups/" + groupId + "/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createExpenseBody()))
                .andReturn();
    }

    @Test
    void senza_token_l_api_risponde_401_in_problem_json() throws Exception {
        mockMvc.perform(get("/api/v1/groups/" + groupId + "/balances"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PROBLEM_JSON_VALUE));
    }

    @Test
    void creazione_spesa_con_quote_relative() throws Exception {
        MvcResult result = createExpense(UUID.randomUUID().toString());

        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        assertThat(result.getResponse().getHeader(HttpHeaders.ETAG)).isEqualTo("\"1\"");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION)).contains("/api/v1/expenses/");

        JsonNode expense = json(result);
        assertThat(expense.get("total").get("amount").asText()).isEqualTo("120.00");
        assertThat(expense.get("splits")).hasSize(3);
        assertThat(amountFor(expense.get("splits"), marcoId, "owed")).isEqualTo("60.00");
        assertThat(amountFor(expense.get("splits"), giuliaId, "owed")).isEqualTo("30.00");
        assertThat(amountFor(expense.get("splits"), lucaId, "owed")).isEqualTo("30.00");
        assertThat(amountFor(expense.get("netEffect"), marcoId, "amount")).isEqualTo("40.00");
        assertThat(amountFor(expense.get("netEffect"), giuliaId, "amount")).isEqualTo("-10.00");
    }

    @Test
    void la_stessa_chiave_di_idempotenza_non_crea_una_seconda_spesa() throws Exception {
        String key = UUID.randomUUID().toString();

        MvcResult first = createExpense(key);
        MvcResult replay = createExpense(key);

        assertThat(first.getResponse().getStatus()).isEqualTo(201);
        assertThat(replay.getResponse().getStatus()).isEqualTo(201);
        assertThat(replay.getResponse().getHeader("Idempotency-Replayed")).isEqualTo("true");
        assertThat(json(replay).get("id").asText()).isEqualTo(json(first).get("id").asText());

        mockMvc.perform(get("/api/v1/groups/" + groupId + "/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void la_stessa_chiave_con_un_contenuto_diverso_viene_rifiutata() throws Exception {
        String key = UUID.randomUUID().toString();
        createExpense(key);

        mockMvc.perform(post("/api/v1/groups/" + groupId + "/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createExpenseBody().replace("120.00", "130.00")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("idempotency-key-reuse"));
    }

    @Test
    void saldi_del_gruppo_separati_per_valuta() throws Exception {
        createExpense(UUID.randomUUID().toString());

        JsonNode balances = json(mockMvc.perform(get("/api/v1/groups/" + groupId + "/balances")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simplifyDebts").value(true))
                .andReturn());

        assertThat(balances.get("currencies")).hasSize(1);
        JsonNode eur = balances.get("currencies").get(0);
        assertThat(eur.get("currency").asText()).isEqualTo("EUR");
        assertThat(amountFor(eur.get("net"), marcoId, "amount")).isEqualTo("40.00");
        assertThat(amountFor(eur.get("net"), giuliaId, "amount")).isEqualTo("-10.00");
        assertThat(amountFor(eur.get("net"), lucaId, "amount")).isEqualTo("-30.00");
        assertThat(balances.get("viewerSummary").get(0).get("amount").asText()).isEqualTo("40.00");
    }

    @Test
    void transazioni_suggerite_e_rimborso() throws Exception {
        createExpense(UUID.randomUUID().toString());

        JsonNode suggested = json(mockMvc.perform(
                        get("/api/v1/groups/" + groupId + "/settlements/suggested")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.algorithm").value("GREEDY_MAX_FLOW_HEURISTIC"))
                .andReturn());

        assertThat(suggested.get("byCurrency").get(0).get("transactions")).hasSize(2);

        JsonNode settlement = json(mockMvc.perform(post("/api/v1/groups/" + groupId + "/settlements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromUserId":"%s","toUserId":"%s",
                                 "amount":{"amount":"30.00","currency":"EUR"},
                                 "date":"2026-08-18","method":"BANK_TRANSFER"}"""
                                .formatted(lucaId, marcoId)))
                .andExpect(status().isCreated())
                .andReturn());

        assertThat(settlement.get("warnings")).isEmpty();
        JsonNode after = settlement.get("balancesAfter").get("currencies").get(0).get("net");
        assertThat(amountFor(after, lucaId, "amount")).isEqualTo("0.00");
        assertThat(amountFor(after, marcoId, "amount")).isEqualTo("10.00");
    }

    @Test
    void il_pagamento_in_eccesso_viene_accettato_con_segnalazione() throws Exception {
        createExpense(UUID.randomUUID().toString());

        mockMvc.perform(post("/api/v1/groups/" + groupId + "/settlements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromUserId":"%s","toUserId":"%s",
                                 "amount":{"amount":"50.00","currency":"EUR"},
                                 "date":"2026-08-18","method":"CASH"}"""
                                .formatted(giuliaId, marcoId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.warnings[0].code").value("settlement-exceeds-balance"));
    }

    @Test
    void una_modifica_su_versione_superata_riceve_412() throws Exception {
        String expenseId = json(createExpense(UUID.randomUUID().toString())).get("id").asText();

        mockMvc.perform(put("/api/v1/expenses/" + expenseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .header(HttpHeaders.IF_MATCH, "\"99\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createExpenseBody()))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.code").value("version-conflict"));
    }

    @Test
    void una_spesa_sbilanciata_viene_rifiutata_con_422() throws Exception {
        mockMvc.perform(post("/api/v1/groups/" + groupId + "/expenses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"Cena","total":{"amount":"100.00","currency":"EUR"},
                                 "date":"2026-08-17",
                                 "payers":[{"userId":"%s","amount":{"amount":"80.00","currency":"EUR"}}],
                                 "split":{"strategy":"EQUAL","participants":[{"userId":"%s"}]}}"""
                                .formatted(marcoId, marcoId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("payers-sum-mismatch"));
    }

    @Test
    void la_modifica_registra_una_revisione_nello_storico() throws Exception {
        String expenseId = json(createExpense(UUID.randomUUID().toString())).get("id").asText();

        mockMvc.perform(put("/api/v1/expenses/" + expenseId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .header(HttpHeaders.IF_MATCH, "\"1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createExpenseBody().replace("Cena Osteria del Porto", "Cena di compleanno")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"2\""));

        mockMvc.perform(get("/api/v1/expenses/" + expenseId + "/revisions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].type").value("UPDATED"))
                .andExpect(jsonPath("$[1].changes[0].field").value("description"));
    }

    @Test
    void la_dashboard_dell_utente_aggrega_le_posizioni() throws Exception {
        createExpense(UUID.randomUUID().toString());

        mockMvc.perform(get("/api/v1/users/me/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.youAreOwed[0].amount").value("40.00"))
                .andExpect(jsonPath("$.groups[0].name").value("Viaggio Lisbona"));
    }

    private String amountFor(JsonNode array, String userId, String field) {
        for (JsonNode node : array) {
            if (node.get("user").get("id").asText().equals(userId)) {
                return node.get(field).get("amount").asText();
            }
        }
        throw new AssertionError("Utente non presente nell'elenco: " + userId);
    }
}
