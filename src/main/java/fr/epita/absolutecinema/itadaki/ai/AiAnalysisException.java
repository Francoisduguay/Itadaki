package fr.epita.absolutecinema.itadaki.ai;

/** The model could not be reached or returned an unusable answer. */
public class AiAnalysisException extends RuntimeException {

    private final boolean timeout;

    public AiAnalysisException(String message, Throwable cause, boolean timeout) {
        super(message, cause);
        this.timeout = timeout;
    }

    public AiAnalysisException(String message) {
        this(message, null, false);
    }

    public boolean isTimeout() {
        return timeout;
    }
}
