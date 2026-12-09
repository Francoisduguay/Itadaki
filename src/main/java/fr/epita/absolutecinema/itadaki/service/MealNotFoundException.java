package fr.epita.absolutecinema.itadaki.service;

public class MealNotFoundException extends RuntimeException {

    public MealNotFoundException(Long id) {
        super("Meal " + id + " not found");
    }
}
