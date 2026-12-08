package es.mjsplayground.acda.mongodb.liga.model.entity;

import com.fasterxml.jackson.annotation.JsonProperty;

public record Aportacion(String jugadorId, @JsonProperty(required = true) int goles, @JsonProperty(required = true) int asistencias) {}
