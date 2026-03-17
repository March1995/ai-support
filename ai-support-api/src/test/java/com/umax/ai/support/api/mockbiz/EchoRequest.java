package com.umax.ai.support.api.mockbiz;

import com.umax.ai.support.api.annotation.AiParam;

public class EchoRequest {

    @AiParam(name = "message", description = "Message to echo", required = true)
    private String message;

    @AiParam(name = "repeat", description = "Repeat count")
    private int repeat;

    @AiParam(name = "uppercase", description = "Whether the message should be uppercase")
    private boolean uppercase;

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public int getRepeat() {
        return repeat;
    }

    public void setRepeat(int repeat) {
        this.repeat = repeat;
    }

    public boolean isUppercase() {
        return uppercase;
    }

    public void setUppercase(boolean uppercase) {
        this.uppercase = uppercase;
    }
}
