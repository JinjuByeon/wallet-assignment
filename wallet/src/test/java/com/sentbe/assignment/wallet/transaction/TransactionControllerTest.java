package com.sentbe.assignment.wallet.transaction;

import com.sentbe.assignment.wallet.transaction.dto.TransactionListResponse;
import com.sentbe.assignment.wallet.transaction.dto.TransactionResponse;
import com.sentbe.assignment.wallet.transaction.service.WalletTransactionQueryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(com.sentbe.assignment.wallet.transaction.controller.TransactionController.class)
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WalletTransactionQueryService walletTransactionQueryService;

    @Test
    @DisplayName("거래내역 조회 성공")
    void getTransactions_success() throws Exception {
        TransactionListResponse response = new TransactionListResponse(List.of());
        when(walletTransactionQueryService.getTransactions(1L)).thenReturn(response);

        mockMvc.perform(get("/api/v1/wallets/1/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactions").isArray());
    }
}
