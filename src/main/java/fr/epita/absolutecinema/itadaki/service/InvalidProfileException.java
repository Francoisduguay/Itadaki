package fr.epita.absolutecinema.itadaki.service;

/** The profile cannot be used for the requested calculation or plan. */
public class InvalidProfileException extends RuntimeException {

    public InvalidProfileException(String message) {
        super(message);
    }
}
