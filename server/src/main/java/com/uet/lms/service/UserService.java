package com.uet.lms.service;

import com.uet.lms.dto.PageResponse;
import com.uet.lms.dto.UserDtos;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.ConflictException;
import com.uet.lms.exception.ForbiddenException;
import com.uet.lms.exception.NotFoundException;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.Borrow;
import com.uet.lms.model.BorrowStatus;
import com.uet.lms.model.Role;
import com.uet.lms.model.User;
import com.uet.lms.repository.BorrowRepository;
import com.uet.lms.repository.SubscriptionRepository;
import com.uet.lms.repository.UserRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.util.ActivityLogger;
import com.uet.lms.util.IdValidator;
import com.uet.lms.util.ResponseBuilder;
import com.uet.lms.util.ValidationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserService {
    private static final Set<Role> STAFF_CREATE = EnumSet.of(Role.LIBRARIAN, Role.LIBRARIAN_ASSISTANT, Role.SUPPLIER);
    private static final Set<Role> ROLE_CHANGE = EnumSet.of(Role.USER, Role.LIBRARIAN, Role.LIBRARIAN_ASSISTANT, Role.SUPPLIER);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SubscriptionService subscriptionService;
    private final SubscriptionRepository subscriptionRepository;
    private final BorrowRepository borrowRepository;
    private final BorrowService borrowService;
    private final ActivityLogger activityLogger;

    public PageResponse<UserDtos.UserResponse> list(String search, String role, String status, Integer page, Integer size) {
        int p = ValidationHelper.clampPage(page);
        int s = ValidationHelper.clampSize(size);
        List<UserDtos.UserResponse> items = userRepository.findAll().stream()
                .filter(u -> role == null || role.isBlank() || u.getRole().name().equalsIgnoreCase(role))
                .filter(u -> status == null || status.isBlank()
                        || ("active".equalsIgnoreCase(status) && u.isActive())
                        || ("inactive".equalsIgnoreCase(status) && !u.isActive())
                        || ("verified".equalsIgnoreCase(status) && u.isVerified())
                        || ("unverified".equalsIgnoreCase(status) && !u.isVerified()))
                .filter(u -> search == null || search.isBlank()
                        || u.getName().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))
                        || u.getEmail().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT)))
                .sorted(Comparator.comparing(User::getName, String.CASE_INSENSITIVE_ORDER))
                .map(this::toResponse)
                .toList();
        return ResponseBuilder.page(items, p, s);
    }

    public UserDtos.UserResponse create(UserDtos.CreateUserRequest request, AuthUser actor) {
        if (!STAFF_CREATE.contains(request.getRole())) {
            throw new BadRequestException("Admin can create only librarian, assistant, or supplier accounts");
        }
        String email = ValidationHelper.normalizeEmail(request.getEmail());
        ValidationHelper.requirePassword(request.getPassword());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists");
        }
        User user = userRepository.save(User.builder()
                .name(ValidationHelper.requireText(request.getName(), "Name"))
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(request.getRole())
                .verified(true)
                .active(true)
                .createdAt(Instant.now())
                .build());
        activityLogger.success(ActivityModule.USER, "CREATE", actor, List.of(user.getId()),
                "Created " + user.getRole() + " " + email);
        return toResponse(user);
    }

    public UserDtos.UserResponse changeRole(String id, Role role, AuthUser actor) {
        User user = requireMutable(id);
        if (!ROLE_CHANGE.contains(role) || role == Role.ADMIN) {
            throw new BadRequestException("Role cannot be changed to this value");
        }
        if (user.getRole() == Role.ADMIN) {
            throw new ForbiddenException("Admin accounts cannot be updated through general routes");
        }
        user.setRole(role);
        userRepository.save(user);
        if (role == Role.USER && subscriptionRepository.findByUserId(user.getId()).isEmpty()) {
            subscriptionService.createDefault(user.getId());
        }
        activityLogger.success(ActivityModule.USER, "CHANGE_ROLE", actor, List.of(id), "Role set to " + role);
        return toResponse(user);
    }

    public UserDtos.UserResponse setActive(String id, boolean active, AuthUser actor) {
        User user = requireMutable(id);
        user.setActive(active);
        userRepository.save(user);
        activityLogger.success(ActivityModule.USER, active ? "ACTIVATE" : "DEACTIVATE", actor, List.of(id),
                (active ? "Activated " : "Deactivated ") + user.getEmail());
        return toResponse(user);
    }

    public void delete(String id, AuthUser actor) {
        User user = requireMutable(id);
        List<Borrow> active = borrowRepository.findByUserIdAndStatus(user.getId(), BorrowStatus.ACTIVE);
        for (Borrow borrow : active) {
            borrowService.markLostAndFine(borrow);
        }
        subscriptionRepository.findByUserId(user.getId()).ifPresent(subscriptionRepository::delete);
        userRepository.delete(user);
        activityLogger.success(ActivityModule.USER, "DELETE", actor, List.of(id),
                "Deleted user " + user.getEmail() + " after converting active borrows to lost");
    }

    public UserDtos.UserResponse get(String id) {
        IdValidator.requireObjectId(id, "user id");
        return toResponse(userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found")));
    }

    private User requireMutable(String id) {
        IdValidator.requireObjectId(id, "user id");
        User user = userRepository.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        if (user.getRole() == Role.ADMIN) {
            throw new ForbiddenException("Admin accounts cannot be updated, deactivated, or deleted");
        }
        return user;
    }

    public UserDtos.UserResponse toResponse(User user) {
        return UserDtos.UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole())
                .verified(user.isVerified())
                .active(user.isActive())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
