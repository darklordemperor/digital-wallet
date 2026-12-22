package com.example.wallet;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.wallet.payment.application.usecase.TopupUseCase;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class PaymentAliasIntegrationTest {

    private static final String PASSWORD = "StrongPassword123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TopupUseCase topupUseCase;

    @Test
    void banksShouldListThaiBanksWithAccountLengths() throws Exception {
        Account alice = register("banks", "Alice Banks");
        mockMvc.perform(get("/api/v1/banks").header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(14))
                .andExpect(jsonPath("$[?(@.code == '004')].shortName").value("KBANK"))
                .andExpect(jsonPath("$[?(@.code == '030')].accountLengths[*]", Matchers.contains(12, 15)));
    }

    @Test
    void linkingShouldNormalizeValidateAndRejectDuplicates() throws Exception {
        Account bob = register("link-bob", "Bob Builder");
        Account carol = register("link-carol", "Carol Chan");
        String phone = randomPhone();
        String account = randomDigits(10);

        link(
                        bob,
                        "PROMPTPAY_PHONE",
                        null,
                        phone.substring(0, 3) + "-" + phone.substring(3, 6) + "-" + phone.substring(6))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.value").value(phone))
                .andExpect(jsonPath("$.display")
                        .value("PromptPay " + phone.substring(0, 3) + "-xxx-" + phone.substring(6)));
        link(bob, "BANK_ACCOUNT", "004", account)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.display").value("KBANK xxx-x-x" + account.substring(5, 9) + "-x"));

        // +66 form of the same number belongs to Bob already.
        link(carol, "PROMPTPAY_PHONE", null, "+66" + phone.substring(1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALIAS_ALREADY_LINKED"));
        link(carol, "BANK_ACCOUNT", "004", randomDigits(12))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_RECIPIENT"))
                .andExpect(jsonPath("$.detail").value("KBANK account numbers have 10 digits."));
        link(carol, "BANK_ACCOUNT", "030", randomDigits(15)).andExpect(status().isCreated());
        link(carol, "BANK_ACCOUNT", "999", randomDigits(10)).andExpect(status().isUnprocessableContent());
        link(carol, "PROMPTPAY_PHONE", null, "0212345678").andExpect(status().isUnprocessableContent());

        mockMvc.perform(get("/api/v1/me/aliases").header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void transferByBankAccountShouldShowMaskedNamesAndHideEmails() throws Exception {
        Account alice = register("alias-alice", "Alice Anders");
        Account bob = register("alias-bob", "Bob Builder");
        String account = randomDigits(10);
        link(bob, "BANK_ACCOUNT", "014", account).andExpect(status().isCreated());
        topupUseCase.execute(alice.userId(), "top-" + UUID.randomUUID(), new BigDecimal("500.00"), "req");

        String maskedDisplay = "SCB xxx-x-x" + account.substring(5, 9) + "-x";
        perform(alice, post("/api/v1/recipients/lookup"), recipientJson("BANK_ACCOUNT", "014", account))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maskedName").value("Bob B***"))
                .andExpect(jsonPath("$.maskedValue").value("xxx-x-x" + account.substring(5, 9) + "-x"));
        perform(alice, post("/api/v1/recipients/lookup"), recipientJson("BANK_ACCOUNT", "014", randomDigits(10)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RECIPIENT_NOT_FOUND"));
        perform(bob, post("/api/v1/recipients/lookup"), recipientJson("BANK_ACCOUNT", "014", account))
                .andExpect(jsonPath("$.code").value("SELF_TRANSFER_NOT_ALLOWED"));

        String body = "{\"recipient\":" + recipientJson("BANK_ACCOUNT", "014", account) + ",\"amount\":120.00}";
        MvcResult created = mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice))
                        .header("Idempotency-Key", "alias-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recipientEmail").doesNotExist())
                .andExpect(jsonPath("$.recipientName").value("Bob B***"))
                .andExpect(jsonPath("$.recipientDisplay").value(maskedDisplay))
                .andExpect(jsonPath("$.balanceAfter").value(380.00))
                .andReturn();
        String transferId = objectMapper
                .readTree(created.getResponse().getContentAsString())
                .get("transferId")
                .asText();

        // Receipt: each party sees its own balance; nobody else can open it.
        mockMvc.perform(get("/api/v1/transfers/{id}/receipt", transferId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewerRole").value("SENDER"))
                .andExpect(jsonPath("$.recipientDisplay").value(maskedDisplay))
                .andExpect(jsonPath("$.recipientType").value("BANK_ACCOUNT"))
                .andExpect(jsonPath("$.recipientBankCode").value("014"))
                .andExpect(jsonPath("$.senderName").value("Alice A***"))
                .andExpect(jsonPath("$.fee").value(0.00))
                .andExpect(jsonPath("$.balanceAfter").value(380.00))
                .andExpect(jsonPath("$.reference").value(org.hamcrest.Matchers.matchesPattern("[0-9A-F]{12}")));
        mockMvc.perform(get("/api/v1/transfers/{id}/receipt", transferId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .andExpect(jsonPath("$.viewerRole").value("RECIPIENT"))
                .andExpect(jsonPath("$.balanceAfter").value(120.00));
        // Favorite: only the sender can save it; it keeps the full account for pre-filling.
        MvcResult fav = perform(
                        alice,
                        post("/api/v1/favorites"),
                        "{\"transferId\":\"" + transferId + "\",\"nickname\":\"Bob rent\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recipientValue").value(account))
                .andExpect(jsonPath("$.recipientDisplay").value(maskedDisplay))
                .andExpect(jsonPath("$.recipientName").value("Bob B***"))
                .andExpect(jsonPath("$.amount").value(120.00))
                .andReturn();
        perform(bob, post("/api/v1/favorites"), "{\"transferId\":\"" + transferId + "\"}")
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/favorites").header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nickname").value("Bob rent"));
        String favoriteId = objectMapper
                .readTree(fav.getResponse().getContentAsString())
                .get("id")
                .asText();
        mockMvc.perform(delete("/api/v1/favorites/{id}", favoriteId).header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isNoContent());

        Account stranger = register("alias-stranger", "Stranger Danger");
        mockMvc.perform(get("/api/v1/transfers/{id}/receipt", transferId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(stranger)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/transactions").header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(jsonPath("$.items[0].counterpartyEmail").value(maskedDisplay));
        mockMvc.perform(get("/api/v1/transactions").header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .andExpect(jsonPath("$.items[0].counterpartyEmail").value("Alice Anders"));
    }

    @Test
    void transferShouldRequireExactlyOneRecipientForm() throws Exception {
        Account alice = register("both-alice", "Alice Both");
        String body = "{\"recipient\":" + recipientJson("PROMPTPAY_PHONE", null, randomPhone())
                + ",\"recipientEmail\":\"x@example.com\",\"amount\":1.00}";
        mockMvc.perform(post("/api/v1/transfers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice))
                        .header("Idempotency-Key", "both-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void savedRecipientsShouldUpsertListAndDelete() throws Exception {
        Account alice = register("saved-alice", "Alice Saved");
        String phone = randomPhone();
        String save = "{\"recipient\":" + recipientJson("PROMPTPAY_PHONE", null, phone) + ",\"nickname\":\"Mom\"}";
        perform(alice, post("/api/v1/recipients/saved"), save).andExpect(status().isCreated());
        // Same alias again renames instead of duplicating.
        perform(alice, post("/api/v1/recipients/saved"), save.replace("Mom", "Mother"))
                .andExpect(status().isCreated());

        MvcResult list = mockMvc.perform(
                        get("/api/v1/recipients/saved").header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nickname").value("Mother"))
                .andExpect(jsonPath("$[0].value").value(phone))
                .andReturn();
        String id = objectMapper
                .readTree(list.getResponse().getContentAsString())
                .get(0)
                .get("id")
                .asText();

        mockMvc.perform(delete("/api/v1/recipients/saved/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/recipients/saved/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isNotFound());
    }

    @Test
    void savedRecipientSearchShouldMatchNicknameOrDigitsAndStayWithinTheOwner() throws Exception {
        Account alice = register("search-alice", "Alice Search");
        Account bob = register("search-bob", "Bob Search");
        String momPhone = randomPhone();
        String bossPhone = randomPhone();
        for (String[] entry : new String[][] {{momPhone, "Mom"}, {bossPhone, "Boss 100%"}}) {
            perform(
                            alice,
                            post("/api/v1/recipients/saved"),
                            "{\"recipient\":" + recipientJson("PROMPTPAY_PHONE", null, entry[0]) + ",\"nickname\":\""
                                    + entry[1] + "\"}")
                    .andExpect(status().isCreated());
        }
        perform(
                        bob,
                        post("/api/v1/recipients/saved"),
                        "{\"recipient\":" + recipientJson("PROMPTPAY_PHONE", null, randomPhone())
                                + ",\"nickname\":\"Mom of Bob\"}")
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/recipients/saved")
                        .param("q", "mo")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nickname").value("Mom"));
        mockMvc.perform(get("/api/v1/recipients/saved")
                        .param("q", bossPhone.substring(3, 8))
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(jsonPath("$[0].nickname").value("Boss 100%"));
        // % is matched literally, not as a wildcard.
        mockMvc.perform(get("/api/v1/recipients/saved")
                        .param("q", "%")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/v1/recipients/saved")
                        .param("q", "Mom")
                        .param("limit", "1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nickname").value("Mom of Bob"));
        mockMvc.perform(get("/api/v1/recipients/saved")
                        .param("bankCode", "x1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void scheduledTransferShouldAcceptPromptPayRecipient() throws Exception {
        Account alice = register("sched-alias-alice", "Alice Sched");
        Account bob = register("sched-alias-bob", "Bob Sched");
        String phone = randomPhone();
        link(bob, "PROMPTPAY_PHONE", null, phone).andExpect(status().isCreated());

        String body = "{\"recipient\":" + recipientJson("PROMPTPAY_PHONE", null, phone)
                + ",\"amount\":10.00,\"frequency\":\"MONTHLY\",\"startAt\":\""
                + Instant.now().plus(1, ChronoUnit.DAYS) + "\"}";
        perform(alice, post("/api/v1/scheduled-transfers"), body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recipientType").value("PROMPTPAY_PHONE"))
                .andExpect(jsonPath("$.recipientEmail").doesNotExist())
                .andExpect(jsonPath("$.recipientDisplay")
                        .value("PromptPay " + phone.substring(0, 3) + "-xxx-" + phone.substring(6)));
    }

    private ResultActions link(Account account, String type, String bankCode, String value) throws Exception {
        return perform(account, post("/api/v1/me/aliases"), recipientJson(type, bankCode, value));
    }

    private ResultActions perform(Account account, MockHttpServletRequestBuilder builder, String body)
            throws Exception {
        return mockMvc.perform(builder.header(HttpHeaders.AUTHORIZATION, bearer(account))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String recipientJson(String type, String bankCode, String value) throws Exception {
        java.util.Map<String, String> map = new java.util.LinkedHashMap<>();
        map.put("type", type);
        if (bankCode != null) {
            map.put("bankCode", bankCode);
        }
        map.put("value", value);
        return objectMapper.writeValueAsString(map);
    }

    /** Random numbers keep tests independent: aliases are unique across the shared database. */
    private static String randomPhone() {
        return "08" + randomDigits(8);
    }

    private static String randomDigits(int length) {
        StringBuilder digits = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            digits.append(ThreadLocalRandom.current().nextInt(10));
        }
        return digits.toString();
    }

    private Account register(String prefix, String fullName) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.com";
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("email", email, "password", PASSWORD, "fullName", fullName))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new Account(
                UUID.fromString(json.get("user").get("id").asText()),
                json.get("accessToken").asText());
    }

    private static String bearer(Account account) {
        return "Bearer " + account.token();
    }

    private record Account(UUID userId, String token) {}
}
