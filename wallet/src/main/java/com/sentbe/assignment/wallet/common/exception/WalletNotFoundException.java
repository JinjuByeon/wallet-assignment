package com.sentbe.assignment.wallet.common.exception;

public class WalletNotFoundException extends BusinessException {

    public WalletNotFoundException() {
        super(ErrorCode.WALLET_NOT_FOUND);
    }
}
