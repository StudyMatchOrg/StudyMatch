package pt.upt.studymatch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pt.upt.studymatch.domain.Role;

/**
 * Changes to an account (admin only). The username cannot change. The password is optional: when
 * it is left out or empty, the current password is kept. Passwords are never sent back.
 */
public record AccountUpdateRequest(
        @NotBlank @Size(max = 100) String displayName,
        @NotNull Role role,
        @Size(max = 72) String password) {
}
