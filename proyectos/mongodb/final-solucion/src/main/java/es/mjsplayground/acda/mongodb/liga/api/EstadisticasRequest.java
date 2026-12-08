package es.mjsplayground.acda.mongodb.liga.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;

public record EstadisticasRequest(@Min(0) @Max(20) @JsonProperty(required = true) int goles, @Min(0) @Max(20) @JsonProperty(required = true) int asistencias) {}
