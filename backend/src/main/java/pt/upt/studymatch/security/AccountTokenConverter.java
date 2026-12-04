package pt.upt.studymatch.security;

import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.repository.UserAccountRepository;

/**
 * Turns a valid login token into the logged-in account, reading the account's current role from
 * the database on every request. A token is valid for hours, so this is what makes a deleted
 * account lose access at once (401) and a changed role apply straight away.
 */
@Component
public class AccountTokenConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserAccountRepository accountRepository;

    public AccountTokenConverter(UserAccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt token) {
        UserAccount account = accountRepository.findByUsername(token.getSubject())
                .orElseThrow(() -> new InvalidBearerTokenException("The account of this login no longer exists"));
        return new JwtAuthenticationToken(token,
                List.of(new SimpleGrantedAuthority("ROLE_" + account.getRole().name())), account.getUsername());
    }
}
