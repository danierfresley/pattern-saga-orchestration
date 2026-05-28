package com.transaction.infrastructure.adapter.out.persistence;

import com.transaction.domain.model.Customer;
import com.transaction.domain.model.Transaction;
import com.transaction.domain.model.TransactionStatus;

final class TransactionPersistenceMapper {

    private TransactionPersistenceMapper() {
    }

    static CustomerEntity toCustomerEntity(Customer customer, java.time.Instant createdAt) {
        CustomerEntity entity = new CustomerEntity();
        entity.setId(customer.id());
        entity.setDocumentType(customer.documentType());
        entity.setDocumentNumber(customer.documentNumber());
        entity.setCountryCallingCode(customer.countryCallingCode());
        entity.setPhoneNumber(customer.phoneNumber());
        entity.setEmail(customer.email());
        entity.setFirstName(customer.firstName());
        entity.setSecondName(customer.secondName());
        entity.setFirstSurname(customer.firstSurname());
        entity.setSecondSurname(customer.secondSurname());
        entity.setCreatedAt(createdAt);
        return entity;
    }

    static TransactionEntity toTransactionEntity(Transaction transaction, CustomerEntity customerEntity) {
        TransactionEntity entity = new TransactionEntity();
        entity.setId(transaction.id());
        entity.setClientTransactionId(transaction.clientTransactionId());
        entity.setCustomer(customerEntity);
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
        entity.setCreatedAt(transaction.createdAt());
        entity.setUpdatedAt(transaction.updatedAt());
        return entity;
    }

    static Transaction toDomain(TransactionEntity entity) {
        Customer customer = new Customer(
                entity.getCustomer().getId(),
                entity.getCustomer().getDocumentType(),
                entity.getCustomer().getDocumentNumber(),
                entity.getCustomer().getCountryCallingCode(),
                entity.getCustomer().getPhoneNumber(),
                entity.getCustomer().getEmail(),
                entity.getCustomer().getFirstName(),
                entity.getCustomer().getSecondName(),
                entity.getCustomer().getFirstSurname(),
                entity.getCustomer().getSecondSurname()
        );
        return new Transaction(
                entity.getId(),
                entity.getClientTransactionId(),
                customer,
                entity.getAmountCents(),
                entity.getCurrencyCode(),
                entity.getCountryCode(),
                entity.getPaymentMethodId(),
                entity.getWebhookUrl(),
                entity.getRedirectUrl(),
                entity.getDescription(),
                entity.getExpirationTime(),
                TransactionStatus.valueOf(entity.getStatus()),
                entity.getProviderReference(),
                entity.getProcessingDate(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
