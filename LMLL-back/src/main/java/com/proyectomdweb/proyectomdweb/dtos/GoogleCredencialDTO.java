package com.proyectomdweb.proyectomdweb.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GoogleCredencialDTO(@NotBlank @Size(max = 12000) String credential) {
    @Override public String toString() { return "GoogleCredencialDTO"; }
}
