package com.umax.ai.support.api.mockbiz;

import com.umax.ai.support.api.annotation.AiParam;

public class OrderSummaryRequest {

    @AiParam(name = "orderNo", description = "Order number", required = true)
    private String orderNo;

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }
}
