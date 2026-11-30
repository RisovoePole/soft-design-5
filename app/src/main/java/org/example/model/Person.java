package org.example.model;

/**
 * Immutable data record. Encapsulates data only, without any behaviour.
 */
public record Person(int id, String name, int age, String city) {}
