package com.transaction.domain.port.in;

import com.transaction.domain.model.CreateTransactionCommand;
import com.transaction.domain.model.Transaction;

public interface CreateTransactionUseCase {

    Transaction execute(CreateTransactionCommand command);
}
