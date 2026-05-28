package com.transaction.application.service;

import com.transaction.domain.model.Transaction;
import com.transaction.domain.port.in.GetTransactionUseCase;
import com.transaction.domain.port.out.TransactionRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
public class GetTransactionService implements GetTransactionUseCase {

    private final TransactionRepository transactionRepository;

    public GetTransactionService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Override
    public Optional<Transaction> findById(UUID transactionId) {
        return transactionRepository.findById(transactionId);
    }
}
