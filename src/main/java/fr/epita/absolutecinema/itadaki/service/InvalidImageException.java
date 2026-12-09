package fr.epita.absolutecinema.itadaki.service;

/** The uploaded file is missing, empty or not a supported image. */
public class InvalidImageException extends RuntimeException {

    public InvalidImageException(String message) {
        super(message);
    }
}
