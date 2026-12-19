package tn.unishop.client.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Identité d'un client (création ou identification). */
public record ClientRequest(@NotBlank @Size(max = 120) String nom,
                            @NotBlank @Email @Size(max = 180) String email) { }
