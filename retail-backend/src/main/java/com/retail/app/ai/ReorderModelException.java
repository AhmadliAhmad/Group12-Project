package com.retail.app.ai;

/** A model call that did not produce a usable answer, with the reason used for the fallback. */
public class ReorderModelException extends RuntimeException {

    private final ReorderResult.FallbackReason reason;

    public ReorderModelException(ReorderResult.FallbackReason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    public ReorderResult.FallbackReason reason() {
        return reason;
    }
}
