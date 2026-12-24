package com.devown.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** La contraseña o, si la cuenta solo entra con Google, la palabra ELIMINAR. */
public record DeleteAccountRequest(@NotBlank @Size(max = 72) String confirmation) {
}
