package com.yesilim.agent.run;

/** Uygulamanın bir isteğe verdiği yanıt. */
public record AppResponse(int status, String contentType, String body, long durationMillis) {

    public boolean isSuccess() {
        return status >= 200 && status < 400;
    }
}
