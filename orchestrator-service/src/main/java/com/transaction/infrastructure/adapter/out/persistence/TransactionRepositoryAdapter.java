package com.transaction.infrastructure.adapter.out.persistence;

import com.transaction.domain.model.Transaction;
import com.transaction.domain.port.out.TransactionRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
public class TransactionRepositoryAdapter implements TransactionRepository {

    private final TransactionJpaRepository jpaRepository;
    private final CustomerJpaRepository customerJpaRepository;

    public TransactionRepositoryAdapter(TransactionJpaRepository jpaRepository,
                                        CustomerJpaRepository customerJpaRepository) {
        this.jpaRepository = jpaRepository;
        this.customerJpaRepository = customerJpaRepository;
    }

    @Override
    public Transaction save(Transaction transaction) {
        TransactionEntity entity = jpaRepository.findWithCustomerById(transaction.id())
                .orElseGet(() -> newEntity(transaction));
        apply(transaction, entity);
        TransactionEntity saved = jpaRepository.save(entity);
        return jpaRepository.findWithCustomerById(saved.getId())
                .map(TransactionPersistenceMapper::toDomain)
                .orElseThrow();
    }

    @Override
    public Optional<Transaction> findById(UUID id) {
        return jpaRepository.findWithCustomerById(id).map(TransactionPersistenceMapper::toDomain);
    }

    @Override
    public boolean existsByClientTransactionId(String clientTransactionId) {
        return jpaRepository.existsByClientTransactionId(clientTransactionId);
    }

    private TransactionEntity newEntity(Transaction transaction) {
        CustomerEntity customerEntity = customerJpaRepository.save(
                TransactionPersistenceMapper.toCustomerEntity(transaction.customer(), transaction.createdAt()));
        return TransactionPersistenceMapper.toTransactionEntity(transaction, customerEntity);
    }

    private void apply(Transaction transaction, TransactionEntity entity) {
        entity.setClientTransactionId(transaction.clientTransactionId());
        entity.setAmountCents(transaction.amountCents());
        entity.setCurrencyCode(transaction.currencyCode());
        entity.setCountryCode(transaction.countryCode());
        entity.setPaymentMethodId(transaction.paymentMethodId());
        entity.setWebhookUrl(transaction.webhookUrl());
        entity.setRedirectUrl(transaction.redirectUrl());
        entity.setDescription(transaction.description());
        entity.setExpirationTime(transaction.expirationTime());
        entity.setStatus(transaction.status().name());
        entity.setProviderReference(transaction.providerReference());
        entity.setProcessingDate(transaction.processingDate());
        entity.setUpdatedAt(transaction.updatedAt());
    }
}
