package com.fintrack.apiservice.transaction.service;

import com.fintrack.apiservice.account.entity.AccountStatus;
import com.fintrack.apiservice.account.entity.AccountType;
import com.fintrack.apiservice.account.entity.FinancialAccount;
import com.fintrack.apiservice.transaction.entity.FinancialTransaction;
import com.fintrack.apiservice.transaction.entity.TransactionType;
import com.fintrack.apiservice.user.entity.FintrackUser;
import com.fintrack.apiservice.user.entity.Role;
import com.fintrack.apiservice.user.entity.SupportedCurrency;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FinancialTransactionCsvExportBuilderTest {

    private final FinancialTransactionCsvExportBuilder builder = new FinancialTransactionCsvExportBuilder();

    @Test
    void buildCsvNeutralizesSpreadsheetFormulasAndEscapesQuotes() {
        FintrackUser user = new FintrackUser();
        user.setUsername("ivan");
        user.setEmail("ivan@example.com");
        user.setRole(Role.USER);
        user.setCurrency(SupportedCurrency.USD);

        FinancialAccount account = new FinancialAccount();
        account.setUser(user);
        account.setName("=CMD|'/C calc'!A0");
        account.setAccountType(AccountType.CHECKING);
        account.setOpeningBalance(BigDecimal.ZERO);
        account.setCurrentBalance(BigDecimal.ZERO);
        account.setStatus(AccountStatus.ACTIVE);

        FinancialTransaction tx = FinancialTransaction.createManual(
                account,
                TransactionType.EXPENSE,
                new BigDecimal("19.95"),
                "@SUM(1+1)",
                "+cmd, \"quoted\" note",
                LocalDate.of(2026, 9, 15)
        );

        String csv = new String(builder.buildCsv(List.of(tx)), StandardCharsets.UTF_8);

        assertThat(csv).startsWith("Date,Account,Category,Type,Amount,Currency,Merchant,Description,Status\n");
        assertThat(csv).contains("\"'=CMD|'/C calc'!A0\"");
        assertThat(csv).contains("Uncategorized");
        assertThat(csv).contains("'@SUM(1+1)");
        assertThat(csv).contains("\"'+cmd, \"\"quoted\"\" note\"");
    }

    @Test
    void neutralizeFormulaPrefixesAllDangerousLeadingCharacters() {
        assertThat(FinancialTransactionCsvExportBuilder.neutralizeFormula("=1+1")).isEqualTo("'=1+1");
        assertThat(FinancialTransactionCsvExportBuilder.neutralizeFormula("+1+1")).isEqualTo("'+1+1");
        assertThat(FinancialTransactionCsvExportBuilder.neutralizeFormula("-1+1")).isEqualTo("'-1+1");
        assertThat(FinancialTransactionCsvExportBuilder.neutralizeFormula("@SUM(A1)")).isEqualTo("'@SUM(A1)");
        assertThat(FinancialTransactionCsvExportBuilder.neutralizeFormula("\tcmd")).isEqualTo("'\tcmd");
        assertThat(FinancialTransactionCsvExportBuilder.neutralizeFormula("\rcmd")).isEqualTo("'\rcmd");
        assertThat(FinancialTransactionCsvExportBuilder.neutralizeFormula("Normal Merchant")).isEqualTo("Normal Merchant");
    }
}
