package com.fintrack.apiservice.transaction.service;

import com.fintrack.apiservice.transaction.entity.FinancialTransaction;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class FinancialTransactionCsvExportBuilder {

    private static final String HEADER = "Date,Account,Category,Type,Amount,Currency,Merchant,Description,Status\n";

    public byte[] buildCsv(List<FinancialTransaction> transactions) {
        StringBuilder sb = new StringBuilder(HEADER);
        for (FinancialTransaction tx : transactions) {
            sb.append(csvCell(tx.getTransactionDate().toString())).append(',')
                    .append(csvCell(tx.getAccount().getName())).append(',')
                    .append(csvCell(tx.getCategory() != null ? tx.getCategory().getName() : "Uncategorized")).append(',')
                    .append(csvCell(tx.getTransactionType().name())).append(',')
                    .append(csvCell(tx.getAmount().toPlainString())).append(',')
                    .append(csvCell(tx.getAccount().getUser().getCurrency().name())).append(',')
                    .append(csvCell(tx.getMerchant())).append(',')
                    .append(csvCell(tx.getDescription())).append(',')
                    .append(csvCell(tx.getProcessingStatus().name())).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static String neutralizeFormula(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String trimmedLeading = value.stripLeading();
        if (!trimmedLeading.isEmpty()) {
            char first = trimmedLeading.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                return "'" + value;
            }
        }
        char rawFirst = value.charAt(0);
        if (rawFirst == '\t' || rawFirst == '\r') {
            return "'" + value;
        }
        return value;
    }

    private String csvCell(String rawValue) {
        String safe = neutralizeFormula(rawValue);
        String escaped = safe.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
