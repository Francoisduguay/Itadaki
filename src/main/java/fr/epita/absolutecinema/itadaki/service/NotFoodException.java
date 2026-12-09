package fr.epita.absolutecinema.itadaki.service;

/** The model did not see any food on the photo. */
public class NotFoodException extends RuntimeException {

    private final String seen;

    public NotFoodException(String seen) {
        super("No food detected on this photo" + (seen == null || seen.isBlank() ? "" : " (it looks like: " + seen + ")"));
        this.seen = seen;
    }

    public String getSeen() {
        return seen;
    }
}
