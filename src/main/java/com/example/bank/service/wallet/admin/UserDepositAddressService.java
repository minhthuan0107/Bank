package com.example.bank.service.wallet.admin;

import com.example.bank.dto.request.wallet.admin.SaveUserDepositAddressRequest;
import com.example.bank.dto.response.wallet.admin.UserDepositAddressPageResponse;
import com.example.bank.dto.response.wallet.admin.UserDepositAddressResponse;

public interface UserDepositAddressService {

    UserDepositAddressPageResponse getUsers(String keyword, Boolean assigned, int page, int size);

    UserDepositAddressResponse saveAddress(Long userId, SaveUserDepositAddressRequest request);
}
