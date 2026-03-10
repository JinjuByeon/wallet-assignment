package com.sentbe.assignment.wallet.common.exception;

public class InvalidAmountException extends BusinessException {

    public InvalidAmountException() {
        super(ErrorCode.INVALID_AMOUNT);
    }
}
