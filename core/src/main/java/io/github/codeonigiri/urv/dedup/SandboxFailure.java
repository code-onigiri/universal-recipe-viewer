package io.github.codeonigiri.urv.dedup;

public final class SandboxFailure {
    private final String sourceName;
    private final String context;
    private final Throwable exception;

    public SandboxFailure(String sourceName, String context, Throwable exception) {
        this.sourceName = sourceName;
        this.context = context;
        this.exception = exception;
    }

    public String getSourceName() {
        return sourceName;
    }

    public String getContext() {
        return context;
    }

    public Throwable getException() {
        return exception;
    }
}
