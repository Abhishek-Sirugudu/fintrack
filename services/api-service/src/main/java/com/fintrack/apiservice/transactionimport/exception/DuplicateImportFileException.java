package com.fintrack.apiservice.transactionimport.exception;

public class DuplicateImportFileException extends RuntimeException {

    public DuplicateImportFileException() {
        super("This file has already been imported for this account. Confirm duplicate import to proceed.");
    }
}
