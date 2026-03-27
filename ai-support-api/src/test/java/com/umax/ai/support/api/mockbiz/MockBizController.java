package com.umax.ai.support.api.mockbiz;

import com.umax.ai.support.api.annotation.AiTool;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/biz")
public class MockBizController {

    @PostMapping("/echo")
    @AiTool(name = "biz.echo", description = "Echo input content for manual registration tests")
    public String echo(@RequestBody EchoRequest request) {
        return request.getMessage() + "|" + request.getRepeat() + "|" + request.isUppercase();
    }

    @PostMapping("/order-summary")
    @AiTool(name = "biz.order_summary", description = "Summarize an order by order number", protocol = "GRPC")
    public String orderSummary(@RequestBody OrderSummaryRequest request) {
        if ("SO-1001".equals(request.getOrderNo())) {
            return "SO-1001|PAID|99.00";
        }
        return request.getOrderNo() + "|UNKNOWN|0.00";
    }
}
