package dev.tsumiki.user;

import dev.tsumiki.common.Actor;
import dev.tsumiki.common.ConflictException;
import dev.tsumiki.common.ForbiddenException;
import dev.tsumiki.common.NotFoundException;
import dev.tsumiki.common.UserType;
import dev.tsumiki.common.ValidationException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Users (humans and agents): creation, updates, listing, credentials. The protected GitHub author
 * does not exist for these methods, apart from {@link #findRefs} (it authors comments) and
 * {@link #githubAuthor()}.
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private static final int MIN_PASSWORD_LENGTH = 8;
    /** BCrypt only uses the first 72 bytes and Spring Security rejects longer input. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<UserView> list(boolean includeInactive) {
        return users.findByGithubAuthorFalse(Sort.by(Sort.Order.asc("login").ignoreCase())).stream()
                .filter(user -> includeInactive || user.isActive())
                .map(UserService::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean hasUsers() {
        return users.existsByGithubAuthorFalse();
    }

    @Transactional(readOnly = true)
    public Optional<UserView> findById(long id) {
        return users.findByIdAndGithubAuthorFalse(id).map(UserService::toView);
    }

    /** The user with this login, ignoring case. */
    @Transactional(readOnly = true)
    public Optional<UserView> findByLogin(String login) {
        return users.findByLoginIgnoreCaseAndGithubAuthorFalse(login).map(UserService::toView);
    }

    /** The users with these ids, sorted by login; unknown ids are skipped. */
    @Transactional(readOnly = true)
    public List<UserView> findAllById(Collection<Long> ids) {
        return users.findAllById(ids).stream()
                .sorted(Comparator.comparing(UserEntity::getLogin, String.CASE_INSENSITIVE_ORDER))
                .map(UserService::toView)
                .toList();
    }

    /** References of the users with these ids, by id, loaded in one query; unknown ids are skipped. */
    @Transactional(readOnly = true)
    public Map<Long, UserRef> findRefs(Collection<Long> ids) {
        return users.findAllById(ids).stream()
                .map(UserService::toRef)
                .collect(Collectors.toMap(UserRef::id, Function.identity()));
    }

    @Transactional
    public UserView create(Actor actor, CreateUserCommand command) {
        requireAdmin(actor);
        boolean admin = isAdmin(command);
        if (users.findByLoginIgnoreCase(command.login()).isPresent()) {
            throw new ConflictException("Login '" + command.login() + "' is already taken");
        }
        UserEntity user = new UserEntity(command.login(), command.name(), command.type(), clock.instant());
        user.setAdmin(admin);
        if (command.password() != null) {
            user.setPasswordHash(hash(command.password(), "password"));
        }
        return toView(users.save(user));
    }

    private static boolean isAdmin(CreateUserCommand command) {
        boolean admin = Boolean.TRUE.equals(command.admin());
        if (command.type() == UserType.HUMAN && command.password() == null) {
            throw new ValidationException("password", "is required for humans");
        }
        if (command.type() == UserType.AGENT && command.password() != null) {
            throw new ValidationException("password", "must not be set for agents");
        }
        if (command.type() == UserType.AGENT && admin) {
            throw new ValidationException("admin", "only humans can be admins");
        }
        return admin;
    }

    @Transactional
    public UserView update(Actor actor, long id, UpdateUserCommand command) {
        requireAdmin(actor);
        UserEntity user = users.findByIdAndGithubAuthorFalse(id)
                .orElseThrow(() -> new NotFoundException("User " + id + " not found"));
        boolean self = user.getId() == actor.userId();
        if (self && Boolean.FALSE.equals(command.active())) {
            throw new ConflictException("You cannot deactivate yourself");
        }
        if (self && Boolean.FALSE.equals(command.admin())) {
            throw new ConflictException("You cannot remove your own admin rights");
        }
        if (user.getType() == UserType.AGENT && Boolean.TRUE.equals(command.admin())) {
            throw new ValidationException("admin", "only humans can be admins");
        }
        if (user.getType() == UserType.AGENT && command.password() != null) {
            throw new ValidationException("password", "must not be set for agents");
        }
        if (command.name() != null) {
            user.setName(command.name());
        }
        if (command.active() != null) {
            user.setActive(command.active());
        }
        if (command.admin() != null) {
            user.setAdmin(command.admin());
        }
        if (command.password() != null) {
            user.setPasswordHash(hash(command.password(), "password"));
        }
        return toView(user);
    }

    /** The active human with this login and password, if the credentials are valid. */
    @Transactional(readOnly = true)
    public Optional<UserView> checkCredentials(String login, String rawPassword) {
        return users.findByLoginIgnoreCase(login)
                .filter(UserEntity::isActive)
                .filter(user -> user.getType() == UserType.HUMAN)
                .filter(user -> passwordEncoder.matches(rawPassword, user.getPasswordHash()))
                .map(UserService::toView);
    }

    @Transactional
    public void changePassword(Actor actor, String currentPassword, String newPassword) {
        if (actor.type() != UserType.HUMAN) {
            throw new ForbiddenException("Agents have no password");
        }
        UserEntity user = users.findById(actor.userId())
                .orElseThrow(() -> new NotFoundException("User " + actor.userId() + " not found"));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new ValidationException("currentPassword", "is not correct");
        }
        user.setPasswordHash(hash(newPassword, "newPassword"));
    }

    /**
     * For the GitHub sync only: the inactive agent that authors links and automatic changes,
     * created on first use. It cannot log in, hold tokens, be a member or be managed.
     */
    @Transactional
    public UserRef githubAuthor() {
        UserEntity author = users.findByGithubAuthorTrue().orElseGet(() -> {
            users.insertGithubAuthor();
            return users.findByGithubAuthorTrue().orElseThrow();
        });
        return toRef(author);
    }

    /** Creates a human admin without an actor; used once on first start. */
    @Transactional
    public void bootstrapAdmin(String login, String password) {
        UserEntity admin = new UserEntity(login, login, UserType.HUMAN, clock.instant());
        admin.setAdmin(true);
        admin.setPasswordHash(hash(password, "password"));
        users.save(admin);
    }

    private String hash(String password, String field) {
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException(field, "must have at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new ValidationException(field, "must not be longer than " + MAX_PASSWORD_BYTES + " bytes");
        }
        return passwordEncoder.encode(password);
    }

    private static void requireAdmin(Actor actor) {
        if (!actor.admin()) {
            throw new ForbiddenException("Only admins can manage users");
        }
    }

    private static UserRef toRef(UserEntity user) {
        return new UserRef(user.getId(), user.getLogin(), user.getName(), user.getType());
    }

    private static UserView toView(UserEntity user) {
        return new UserView(user.getId(), user.getLogin(), user.getName(), user.getType(), user.isAdmin(), user.isActive());
    }
}
