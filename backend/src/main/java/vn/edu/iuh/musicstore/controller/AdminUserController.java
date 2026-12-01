package vn.edu.iuh.musicstore.controller;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.repository.UserRepository;
import vn.edu.iuh.musicstore.repository.OrderRepository;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import vn.edu.iuh.musicstore.service.CurrentUser;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_LENGTH = 72;
    private static final String EMPLOYEE_CODE_PATTERN = "[A-Za-z0-9_-]{2,30}";

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.AuditLog audit;
    private final UserRepository repo;
    private final OrderRepository orders;
    private final PasswordEncoder enc;
    private final CurrentUser current;
    private static final Set<String> ROLES = Set.of("ADMIN", "STAFF", "STAFF_LEADER", "CUSTOMER");
    private static final String EMAIL = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";
    public AdminUserController(UserRepository repo, OrderRepository orders, PasswordEncoder enc, CurrentUser current) {
        this.repo = repo;
        this.orders = orders;
        this.enc = enc;
        this.current = current;
    }

    @GetMapping
    public Object list(@RequestParam(required = false) String role, @RequestParam(required = false) String q) {
        String keyword = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return repo.findAll().stream()
                .filter(u -> role == null || role.isBlank() || role.equals(u.getRole()))
                .filter(u -> keyword.isEmpty() || StreamParts.matches(keyword, u.getFullName(), u.getPhone(),
                        u.getUsername(), u.getEmployeeCode(), u.getEmail()))
                .map(AuthController::safe).toList();
    }

    private static class StreamParts {
        static boolean matches(String text, String... parts) {
            for (String part : parts)
                if (part != null && part.toLowerCase(Locale.ROOT).contains(text))
                    return true;
            return false;
        }
    }

    @GetMapping("/{id}/orders")
    public Object customerOrders(@PathVariable Long id) {
        User u = repo.findById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy khách hàng"));
        if (!"CUSTOMER".equals(u.getRole()))
            throw ErrorUtil.bad("Chỉ xem lịch sử mua hàng của Customer");
        return orders.findByCustomerIdOrderByCreatedAtDesc(id);
    }

    public record Form(String username, String email, String password, String fullName, String phone,
                       String employeeCode, String role, Boolean active) {}

    private String email(String value) {
        if (value == null || !value.trim().matches(EMAIL))
            throw ErrorUtil.bad("Email không hợp lệ");
        return value.trim();
    }

    private String phone(String value) {
        return vn.edu.iuh.musicstore.service.PhoneNumbers.normalize(value);
    }

    private String code(String value, String role) {
        if ("CUSTOMER".equals(role))
            return null;
        if (value == null || value.isBlank())
            throw ErrorUtil.bad("Nhân viên phải có mã nhân viên");
        if (!value.trim().matches(EMPLOYEE_CODE_PATTERN))
            throw ErrorUtil.bad("Mã NV chỉ dùng chữ, số, _ hoặc - (2–30 ký tự)");
        return value.trim();
    }

    private void unique(User user) {
        vn.edu.iuh.musicstore.service.PhoneNumbers.unique(repo, user.getPhone(), user.getId());
        for (User other : repo.findAll()) {
            if (Objects.equals(user.getId(), other.getId()))
                continue;
            if (other.getUsername().equalsIgnoreCase(user.getUsername()))
                throw ErrorUtil.bad("Tên đăng nhập đã tồn tại");
            if (other.getEmail().equalsIgnoreCase(user.getEmail()))
                throw ErrorUtil.bad("Email đã được sử dụng");
            if (user.getEmployeeCode() != null && user.getEmployeeCode().equalsIgnoreCase(other.getEmployeeCode()))
                throw ErrorUtil.bad("Mã nhân viên đã được sử dụng");
        }
    }

    @PostMapping
    @Transactional
    public Object create(@RequestBody Form f) {
        if (f.username() == null || f.username().trim().isBlank() || f.fullName() == null || f.fullName().trim().isBlank()
                || f.password() == null || f.password().length() < MIN_PASSWORD_LENGTH
                || f.password().length() > MAX_PASSWORD_LENGTH)
            throw ErrorUtil.bad("Vui lòng nhập đầy đủ tài khoản, họ tên, mật khẩu (8 đến 72 ký tự)");
        if (!ROLES.contains(f.role()))
            throw ErrorUtil.bad("Vai trò không hợp lệ");
        User u = new User();
        u.setUsername(f.username().trim());
        u.setEmail(email(f.email()));
        u.setFullName(f.fullName().trim());
        u.setPhone(phone(f.phone()));
        u.setEmployeeCode(code(f.employeeCode(), f.role()));
        u.setRole(f.role());
        u.setPasswordHash(enc.encode(f.password()));
        u.setIsActive(f.active() == null || f.active());
        u.setEmailVerified(true);
        u.setCreatedAt(LocalDateTime.now());
        u.setLoyaltyPoints(0);
        unique(u);
        User saved = repo.save(u);
        audit.record("CREATE", "users", saved.getId(), Map.of(), audit.snapshot(saved));
        return AuthController.safe(saved);
    }

    @PutMapping("/{id}")
    @Transactional
    public Object update(@PathVariable Long id, @RequestBody Form f) {
        User u = repo.findById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy tài khoản"));
        var before = audit.snapshot(u);
        boolean passwordReset = false;
        if (u.getId().equals(current.get().getId()) && (Boolean.FALSE.equals(f.active()) || f.role() != null
                && !"ADMIN".equals(f.role())))
            throw ErrorUtil.bad("Admin không thể tự khóa hoặc hạ quyền tài khoản của mình");
        if (f.username() != null && !f.username().trim().isBlank())
            u.setUsername(f.username().trim());
        if (f.email() != null)
            u.setEmail(email(f.email()));
        if (f.fullName() != null) {
            if (f.fullName().trim().isBlank())
                throw ErrorUtil.bad("Họ tên là bắt buộc");
            u.setFullName(f.fullName().trim());
        }
        if (f.phone() != null)
            u.setPhone(phone(f.phone()));
        if (f.role() != null) {
            if (!ROLES.contains(f.role()))
                throw ErrorUtil.bad("Vai trò không hợp lệ");
            u.setRole(f.role());
        }
        if (f.employeeCode() != null || f.role() != null) {
            u.setEmployeeCode(code(f.employeeCode() != null ? f.employeeCode() : u.getEmployeeCode(), u.getRole()));
        }
        if (f.active() != null)
            u.setIsActive(f.active());
        if (f.password() != null && !f.password().isBlank()) {
            if (f.password().length() < MIN_PASSWORD_LENGTH || f.password().length() > MAX_PASSWORD_LENGTH)
                throw ErrorUtil.bad("Mật khẩu từ 8 đến 72 ký tự");
            u.setPasswordHash(enc.encode(f.password()));
            u.setTokenVersion((u.getTokenVersion() == null ? 0 : u.getTokenVersion()) + 1); // vô hiệu hóa token cũ
            passwordReset = true;
        }
        unique(u);
        u.setUpdatedAt(LocalDateTime.now());
        audit.record("UPDATE", "users", id, before, audit.snapshot(u));
        if (passwordReset)
            audit.record("PASSWORD_RESET", "users", id, Map.of(), Map.of());
        return AuthController.safe(repo.save(u));
    }
    @PostMapping("/{id}/force-logout")
    @Transactional
    public Object forceLogout(@PathVariable Long id) {
        User u = repo.findById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy tài khoản"));
        u.setTokenVersion((u.getTokenVersion() == null ? 0 : u.getTokenVersion()) + 1);
        u.setUpdatedAt(LocalDateTime.now());
        repo.save(u);
        audit.record("FORCE_LOGOUT", "users", id, Map.of(), Map.of());
        return Map.of("message", "Đã đăng xuất tài khoản khỏi mọi thiết bị");
    }
}
