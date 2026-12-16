package com.fintrack.apiservice.transactionimport.service;

import com.fintrack.apiservice.account.entity.AccountStatus;
import com.fintrack.apiservice.account.entity.FinancialAccount;
import com.fintrack.apiservice.account.exception.FinancialAccountClosedException;
import com.fintrack.apiservice.account.exception.FinancialAccountNotFoundException;
import com.fintrack.apiservice.account.repository.FinancialAccountRepository;
import com.fintrack.apiservice.transactionimport.dto.TransactionImportResponse;
import com.fintrack.apiservice.transactionimport.entity.TransactionImport;
import com.fintrack.apiservice.transactionimport.entity.TransactionImportStatus;
import com.fintrack.apiservice.transactionimport.exception.DuplicateImportFileException;
import com.fintrack.apiservice.transactionimport.exception.TransactionImportStorageException;
import com.fintrack.apiservice.transactionimport.mapper.TransactionImportMapper;
import com.fintrack.apiservice.transactionimport.repository.TransactionImportRepository;
import com.fintrack.apiservice.transactionimport.storage.TransactionImportStorageService;
import com.fintrack.apiservice.transactionimport.validation.TransactionImportFileValidator;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

@Service
public class TransactionImportSubmissionService {

    private static final List<TransactionImportStatus> DUPLICATE_BLOCKING_STATUSES = List.of(
            TransactionImportStatus.QUEUED,
            TransactionImportStatus.RUNNING,
            TransactionImportStatus.COMPLETED
    );

    private final FinancialAccountRepository financialAccountRepository;
    private final TransactionImportFileValidator fileValidator;
    private final TransactionImportStorageService storageService;
    private final TransactionImportPersistenceService persistenceService;
    private final TransactionImportRepository transactionImportRepository;
    private final TransactionImportMapper transactionImportMapper;

    public TransactionImportSubmissionService(FinancialAccountRepository financialAccountRepository,
                                              TransactionImportFileValidator fileValidator,
                                              TransactionImportStorageService storageService,
                                              TransactionImportPersistenceService persistenceService,
                                              TransactionImportRepository transactionImportRepository,
                                              TransactionImportMapper transactionImportMapper) {
        this.financialAccountRepository = financialAccountRepository;
        this.fileValidator = fileValidator;
        this.storageService = storageService;
        this.persistenceService = persistenceService;
        this.transactionImportRepository = transactionImportRepository;
        this.transactionImportMapper = transactionImportMapper;
    }

    public TransactionImportResponse submit(Long userId, Long accountId, MultipartFile file) {
        return submit(userId, accountId, file, false);
    }

    public TransactionImportResponse submit(Long userId, Long accountId, MultipartFile file, boolean confirmDuplicate) {
        String originalFileName = fileValidator.validate(file);

        verifyOwnedActiveAccount(userId, accountId);

        byte[] fileBytes = readFileBytes(file);
        String fileSha256 = computeSha256(fileBytes);

        if (!confirmDuplicate && transactionImportRepository.existsByAccountIdAndFileSha256AndStatusIn(
                accountId, fileSha256, DUPLICATE_BLOCKING_STATUSES)) {
            throw new DuplicateImportFileException();
        }

        String contentType = file.getContentType();
        String sourceObjectKey = storageService.upload(
                userId,
                new ByteArrayInputStream(fileBytes),
                fileBytes.length,
                contentType
        );

        TransactionImport transactionImport;

        try {
            //transactional method that saves into import table and outbox event atomically
            transactionImport = persistenceService.createQueuedImport(
                    userId,
                    accountId,
                    originalFileName,
                    contentType,
                    fileBytes.length,
                    fileSha256,
                    sourceObjectKey
            );
        } catch (RuntimeException exception) {
            storageService.deleteQuietly(sourceObjectKey);
            throw exception;
        }

        return transactionImportMapper.toResponse(transactionImport);
    }

    private void verifyOwnedActiveAccount(Long userId, Long accountId) {
        FinancialAccount account = financialAccountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(FinancialAccountNotFoundException::new);

        if (account.getStatus() == AccountStatus.CLOSED) {
            throw new FinancialAccountClosedException();
        }
    }

    private byte[] readFileBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new TransactionImportStorageException("Failed to read the transaction import file", exception);
        }
    }

    private String computeSha256(byte[] content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(content));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable", exception);
        }
    }
}