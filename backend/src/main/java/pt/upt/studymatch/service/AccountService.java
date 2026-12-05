package pt.upt.studymatch.service;

import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.upt.studymatch.domain.Role;
import pt.upt.studymatch.domain.UserAccount;
import pt.upt.studymatch.dto.AccountRequest;
import pt.upt.studymatch.dto.AccountResponse;
import pt.upt.studymatch.dto.AccountUpdateRequest;
import pt.upt.studymatch.dto.LoginRequest;
import pt.upt.studymatch.dto.LoginResponse;
import pt.upt.studymatch.exception.BusinessRuleException;
import pt.upt.studymatch.exception.ConflictException;
import pt.upt.studymatch.exception.NotFoundException;
import pt.upt.studymatch.exception.UnauthorizedException;
import pt.upt.studymatch.repository.UserAccountRepository;
import pt.upt.studymatch.security.CurrentUser;
import pt.upt.studymatch.security.TokenService;

/**
 * Accounts and login (UC1, UC2). Only admins manage accounts (see SecurityConfig). There is always
 * at least one admin: the last one cannot be deleted or made a teacher, and nobody can delete
 * their own account or change their own role.
 */
@Service
public class AccountService {

    private static final String INVALID_LOGIN = "Invalid username or password";
    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserAccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final CurrentUser currentUser;
    private final UsageChecks usageChecks;
    // Compared against when the username does not exist, so a wrong username takes as long as a
    // wrong password and the response time does not reveal which usernames exist.
    private final String unknownUserHash;

    public AccountService(UserAccountRepository accountRepository, PasswordEncoder passwordEncoder,
            TokenService tokenService, CurrentUser currentUser, UsageChecks usageChecks) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.currentUser = currentUser;
        this.usageChecks = usageChecks;
        this.unknownUserHash = passwordEncoder.encode("not-a-real-password");
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        UserAccount account = accountRepository.findByUsername(normalise(request.username())).orElse(null);
        String hash = account == null ? unknownUserHash : account.getPasswordHash();
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);
        if (account == null || !passwordMatches) {
            throw new UnauthorizedException(INVALID_LOGIN);
        }
        TokenService.IssuedToken token = tokenService.issue(account);
        return new LoginResponse(token.value(), token.expiresAt(), AccountResponse.from(account));
    }

    @Transactional(readOnly = true)
    public AccountResponse me() {
        return AccountResponse.from(currentUser.require());
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> findAll() {
        return accountRepository.findAllByOrderByUsername().stream().map(AccountResponse::from).toList();
    }

    @Transactional
    public AccountResponse register(AccountRequest request) {
        String username = normalise(request.username());
        if (accountRepository.existsByUsername(username)) {
            throw new ConflictException("Username " + username + " is already in use");
        }
        UserAccount account = new UserAccount(username, request.displayName().trim(),
                passwordEncoder.encode(request.password()), request.role());
        return AccountResponse.from(accountRepository.save(account));
    }

    /** Changes the name, the role and, if a new one is given, the password. */
    @Transactional
    public AccountResponse update(Long id, AccountUpdateRequest request) {
        UserAccount account = requireAccount(id);
        if (request.role() != account.getRole()) {
            if (account.getId().equals(currentUser.require().getId())) {
                throw new ConflictException("You cannot change your own role");
            }
            if (account.isAdmin()) {
                requireAnotherAdmin(account, "made a teacher");
            }
        }
        account.change(request.displayName(), request.role());
        String password = request.password();
        if (password != null && !password.isEmpty()) {
            if (password.length() < MIN_PASSWORD_LENGTH) {
                throw new BusinessRuleException("The password needs at least " + MIN_PASSWORD_LENGTH + " characters");
            }
            account.changePasswordHash(passwordEncoder.encode(password));
        }
        return AccountResponse.from(account);
    }

    /**
     * Deletes an account that nothing uses any more: no projects, saved groups or course units
     * (teach or be in charge of). The account loses access at once, even with a valid login token.
     */
    @Transactional
    public void delete(Long id) {
        UserAccount account = requireAccount(id);
        if (account.getId().equals(currentUser.require().getId())) {
            throw new ConflictException("You cannot delete your own account");
        }
        if (account.isAdmin()) {
            requireAnotherAdmin(account, "deleted");
        }
        usageChecks.requireAccountUnused(id, "Account " + account.getUsername());
        accountRepository.delete(account);
    }

    private void requireAnotherAdmin(UserAccount admin, String change) {
        if (accountRepository.countByRole(Role.ADMIN) <= 1) {
            throw new ConflictException(admin.getUsername() + " is the last administrator and cannot be " + change);
        }
    }

    private UserAccount requireAccount(Long id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Account " + id + " does not exist"));
    }

    private static String normalise(String username) {
        return username.trim().toLowerCase();
    }
}
