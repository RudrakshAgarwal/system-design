package com.systemdesign.wallet;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesign.wallet.api.dto.CreateWalletRequest;
import com.systemdesign.wallet.api.dto.HoldActionRequest;
import com.systemdesign.wallet.api.dto.MoneyOperationRequest;
import com.systemdesign.wallet.api.dto.PlaceHoldRequest;
import com.systemdesign.wallet.api.dto.TransferRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class WalletFacadeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void endToEndWalletLifecycle_holdsTransfersAndFilteredStatement() throws Exception {
        // 1. Create wallets
        mockMvc.perform(post("/api/v1/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateWalletRequest("u1"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId", is("u1")))
                .andExpect(jsonPath("$.availableAccountId", is("u1:AVAILABLE")))
                .andExpect(jsonPath("$.holdAccountId", is("u1:HOLD")));

        mockMvc.perform(post("/api/v1/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateWalletRequest("u2"))))
                .andExpect(status().isCreated());

        // 2. Deposit 2000.00 to u1
        mockMvc.perform(post("/api/v1/wallets/u1/deposits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new MoneyOperationRequest(new BigDecimal("2000.00"), "int-dep-1", "Bank transfer"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operationType", is("DEPOSIT")))
                .andExpect(jsonPath("$.lines", hasSize(2)));

        // 3. Place hold 500.00 and capture it
        MvcResult hold1Result = mockMvc.perform(post("/api/v1/wallets/u1/holds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new PlaceHoldRequest(new BigDecimal("500.00"), "int-hold-1", "Buy RELIANCE"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("ACTIVE")))
                .andReturn();

        String hold1Id = objectMapper.readTree(hold1Result.getResponse().getContentAsString()).get("holdId").asText();

        mockMvc.perform(post("/api/v1/wallets/holds/" + hold1Id + "/capture")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new HoldActionRequest("int-cap-1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operationType", is("HOLD_CAPTURE")));

        // 4. Place hold 300.00 and release it
        MvcResult hold2Result = mockMvc.perform(post("/api/v1/wallets/u1/holds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new PlaceHoldRequest(new BigDecimal("300.00"), "int-hold-2", "Cancelled order"))))
                .andExpect(status().isCreated())
                .andReturn();

        String hold2Id = objectMapper.readTree(hold2Result.getResponse().getContentAsString()).get("holdId").asText();

        mockMvc.perform(post("/api/v1/wallets/holds/" + hold2Id + "/release")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new HoldActionRequest("int-rel-1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operationType", is("HOLD_RELEASE")));

        // 5. Transfer 400.00 from u1 to u2 and withdraw 100.00 from u1
        mockMvc.perform(post("/api/v1/wallets/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TransferRequest("u1", "u2", new BigDecimal("400.00"), "int-trf-1", "Split bill"))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/wallets/u1/withdrawals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new MoneyOperationRequest(new BigDecimal("100.00"), "int-wd-1", "Payout"))))
                .andExpect(status().isOk());

        // 6. Verify balances: u1 = 2000 - 500 - 400 - 100 = 1000.00; u2 = 400.00
        mockMvc.perform(get("/api/v1/wallets/u1/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableBalance", is(1000.00)))
                .andExpect(jsonPath("$.heldBalance", is(0.00)))
                .andExpect(jsonPath("$.totalBalance", is(1000.00)));

        mockMvc.perform(get("/api/v1/wallets/u2/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableBalance", is(400.00)));

        // 7. Query filtered statement (TRANSFER and HOLD_CAPTURE only)
        mockMvc.perform(get("/api/v1/wallets/u1/statement")
                        .param("operationTypes", "TRANSFER", "HOLD_CAPTURE")
                        .param("sortOrder", "DESC")
                        .param("page", "0")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", is(2)))
                .andExpect(jsonPath("$.lines", hasSize(2)));
    }

    @Test
    void httpIdempotencyAndDomainErrorMapping() throws Exception {
        mockMvc.perform(post("/api/v1/wallets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateWalletRequest("u-err"))))
                .andExpect(status().isCreated());

        // First deposit
        MoneyOperationRequest depositReq = new MoneyOperationRequest(
                new BigDecimal("250.00"), "http-idem-1", "Initial");
        MvcResult first = mockMvc.perform(post("/api/v1/wallets/u-err/deposits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(depositReq)))
                .andExpect(status().isOk())
                .andReturn();

        // Exact retry returns identical entryId
        MvcResult replay = mockMvc.perform(post("/api/v1/wallets/u-err/deposits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(depositReq)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode firstJson = objectMapper.readTree(first.getResponse().getContentAsString());
        JsonNode replayJson = objectMapper.readTree(replay.getResponse().getContentAsString());
        assertEquals(firstJson.get("entryId").asText(), replayJson.get("entryId").asText());

        // Same key with mismatched amount -> 409 CONFLICT
        MoneyOperationRequest tampered = new MoneyOperationRequest(
                new BigDecimal("999.00"), "http-idem-1", "Tampered");
        mockMvc.perform(post("/api/v1/wallets/u-err/deposits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tampered)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("IDEMPOTENCY_CONFLICT")));

        // Withdraw more than balance -> 422 UNPROCESSABLE_ENTITY
        MoneyOperationRequest overdraft = new MoneyOperationRequest(
                new BigDecimal("500.00"), "http-wd-overdraft", "Too much");
        mockMvc.perform(post("/api/v1/wallets/u-err/withdrawals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overdraft)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode", is("INSUFFICIENT_BALANCE")));

        // Unknown wallet -> 404 NOT_FOUND
        mockMvc.perform(get("/api/v1/wallets/ghost-user/balance"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode", is("WALLET_NOT_FOUND")));

        // Validation error (negative amount) -> 400 BAD_REQUEST
        MoneyOperationRequest invalid = new MoneyOperationRequest(
                new BigDecimal("-10.00"), "http-bad-amt", "Negative");
        mockMvc.perform(post("/api/v1/wallets/u-err/deposits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("VALIDATION_ERROR")));
    }
}