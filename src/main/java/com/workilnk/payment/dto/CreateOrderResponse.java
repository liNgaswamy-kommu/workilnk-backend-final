package com.workilnk.payment.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class CreateOrderResponse {
    private String orderId;
    private BigDecimal amount;
    private String currency;
    private String keyId;
}
