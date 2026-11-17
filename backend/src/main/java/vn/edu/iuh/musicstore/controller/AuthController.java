package vn.edu.iuh.musicstore.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.*;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;
import vn.edu.iuh.musicstore.security.JwtService;
import vn.edu.iuh.musicstore.dto.*;
import vn.edu.iuh.musicstore.service.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final Logger log = LoggerFactory.getLogger(AuthController.class);
    private final UserRepository repo;
    private final UserAddressRepository addresses;
    private final PasswordEncoder encoder;
    private final AuthenticationManager auth;
    private final JwtService jwt;
    private final CurrentUser current;
    private final JavaMailSender mail;

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.security.RequestLimits limits;

    @Value("${app.mail-enabled:false}")
    boolean mailEnabled;

    @Value("${app.dev-verification-log:false}")
    boolean devLog;

    @Value("${app.frontend-url}")
    String frontendUrl;
    public AuthController(UserRepository repo, UserAddressRepository addresses, PasswordEncoder encoder, AuthenticationManager auth,
                          JwtService jwt, CurrentUser current, JavaMailSender mail) {
        this.repo = repo;
        this.addresses = addresses;
        this.encoder = encoder;
        this.auth = auth;
        this.jwt = jwt;
        this.current = current;
        this.mail = mail;
    }

    public static Map<String, Object> safe(User u) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", u.getId());
        r.put("username", u.getUsername());
        r.put("email", u.getEmail());
        r.put("fullName", u.getFullName());
        r.put("phone", u.getPhone());
        r.put("employeeCode", u.getEmployeeCode());
        r.put("role", u.getRole());
        r.put("loyaltyPoints", u.getLoyaltyPoints());
        r.put("emailVerified", u.getEmailVerified());
        r.put("isActive", u.getIsActive());
        return r;
    }

    private String hash(String s) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @PostMapping("/register")
    @Transactional
    public Object register(@Valid @RequestBody RegisterRequest form) {
        String username = form.username().trim();
        String email = form.email().strip().toLowerCase(Locale.ROOT);
        if (repo.existsByUsername(username))
            throw ErrorUtil.bad("Username đã tồn tại");
        if (repo.existsByEmail(email))
            throw ErrorUtil.bad("Email đã tồn tại");
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(form.password()));
        u.setFullName(form.fullName().trim());
        u.setPhone(PhoneNumbers.unique(repo, form.phone(), null));
        u.setRole("CUSTOMER");
        u.setIsActive(true);
        u.setEmailVerified(!mailEnabled);
        u.setLoyaltyPoints(0);
        u.setCreatedAt(LocalDateTime.now());
        if (mailEnabled) {
            issueVerification(u);
        } else {
            repo.save(u);
        }
        return Map.of("verificationRequired", mailEnabled, "message", mailEnabled ? "Đăng ký thành công. Vui lòng kiểm tra email hoặc yêu cầu gửi lại." : "Đăng ký thành công (chế độ học tập: email xác thực được bỏ qua)");
    }

    private void issueVerification(User u) {
        String code = UUID.randomUUID().toString() + UUID.randomUUID();
        u.setEmailVerificationTokenHash(hash(code));
        u.setEmailVerificationExpiresAt(LocalDateTime.now().plusHours(24));
        repo.save(u);
        String email = u.getEmail();
        String link = frontendUrl + "/verify?email=" + java.net.URLEncoder.encode(email, StandardCharsets.UTF_8)
                + "&token=" + code;
        // Commit first; SMTP failure must not roll back a valid registration or token.
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    SimpleMailMessage msg = new SimpleMailMessage();
                    msg.setTo(email);
                    msg.setSubject("Xác nhận tài khoản MusicStore");
                    msg.setText("Liên kết có hiệu lực 24 giờ: " + link);
                    mail.send(msg);
                } catch (RuntimeException ex) {
                    log.warn("Verification email delivery failed: {}", ex.getClass().getSimpleName());
                }
            }
        });
    }

    public record ResendRequest(@NotBlank @Email @Size(max = 150) String email) {}

    @PostMapping("/resend-verification")
    @Transactional
    public Object resend(@Valid @RequestBody ResendRequest input) {
        String email = input.email().strip().toLowerCase(Locale.ROOT);
        if (!limits.allow("verify-email:" + hash(email), 5, 3600))
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Quá nhiều yêu cầu. Vui lòng thử lại sau tối đa 1 giờ.");
        if (mailEnabled) {
            var u = repo.lockByEmail(email).orElse(null);
            if (u != null && Boolean.TRUE.equals(u.getIsActive()) && !Boolean.TRUE.equals(u.getEmailVerified())) {
                var expires = u.getEmailVerificationExpiresAt();
                if (expires == null || !LocalDateTime.now().isBefore(expires.minusHours(24).plusSeconds(60)))
                    issueVerification(u);
            }
        }
        return Map.of("message", "Nếu tài khoản cần xác thực và đã đủ thời gian chờ, email mới sẽ được gửi. Kiểm tra cả thư rác.",
                "retryAfterSeconds", 60);
    }

    @GetMapping("/verify")
    @Transactional
    public Object verify(@RequestParam String email, @RequestParam String token) {
        User u = repo.lockByEmail(email).orElseThrow(() -> ErrorUtil.bad("Email không hợp lệ"));
        if (Boolean.TRUE.equals(u.getEmailVerified()) || !Boolean.TRUE.equals(u.getIsActive()) || u.getEmailVerificationExpiresAt() == null
                || LocalDateTime.now().isAfter(u.getEmailVerificationExpiresAt()) || !hash(token).equals(u.getEmailVerificationTokenHash()))
            throw ErrorUtil.bad("Mã xác nhận hết hạn hoặc không chính xác");
        u.setEmailVerified(true);
        u.setEmailVerificationTokenHash(null);
        u.setEmailVerificationExpiresAt(null);
        repo.save(u);
        return Map.of("message", "Xác nhận email thành công");
    }

    @PostMapping("/login")
    public Object login(@Valid @RequestBody LoginRequest form, jakarta.servlet.http.HttpServletRequest http) {
        // Key by IP + username: a stranger can no longer lock a victim's account by failing logins from another IP.
        String key = http.getRemoteAddr() + "|" + form.username().trim().toLowerCase(Locale.ROOT);
        limits.login(key);
        try {
            auth.authenticate(new UsernamePasswordAuthenticationToken(form.username(), form.password()));
        } catch (AuthenticationException e) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sai tài khoản hoặc mật khẩu / tài khoản đã khóa");
        }
        limits.loginSuccess(key);
        User u = repo.findByUsername(form.username()).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy tài khoản"));
        if (!Boolean.TRUE.equals(u.getEmailVerified()))
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Vui lòng xác thực email");
        return Map.of("token", jwt.generate(u), "user", safe(u));
    }

    @GetMapping("/me")
    public Object me() {
        return safe(current.get());
    }

    public record Profile(String fullName, String phone) {}

    @PutMapping("/me")
    @Transactional
    public Object update(@RequestBody Profile form) {
        User u = current.get();
        if (form.fullName() != null && !form.fullName().isBlank()) {
            String name = form.fullName().trim();
            if (name.length() > 150)
                throw ErrorUtil.bad("Họ tên tối đa 150 ký tự");
            u.setFullName(name);
        }
        if (form.phone() != null) {
            u.setPhone(PhoneNumbers.unique(repo, form.phone(), u.getId()));
        }
        repo.save(u);
        return safe(u);
    }

    @GetMapping("/addresses")
    public Object addresses() {
        return addresses.findByUserId(current.get().getId());
    }

    @PostMapping("/addresses")
    @Transactional
    public Object address(@RequestBody UserAddress input) {
        User u = current.get();
        UserAddress a = new UserAddress();
        a.setUserId(u.getId());
        a.setRecipientName(addressField(input.getRecipientName(), 150, true));
        String phone = PhoneNumbers.normalize(input.getRecipientPhone());
        if (phone == null)
            throw ErrorUtil.bad("Thiếu số điện thoại nhận hàng");
        a.setRecipientPhone(phone);
        a.setProvince(addressField(input.getProvince(), 120, true));
        a.setDistrict(addressField(input.getDistrict(), 120, false));
        a.setWard(addressField(input.getWard(), 120, false));
        a.setAddressLine(addressField(input.getAddressLine(), 300, true));
        a.setIsDefault(input.getIsDefault());
        return addresses.save(a);
    }

    @PutMapping("/addresses/{id}")
    @Transactional
    public Object updateAddress(@PathVariable Long id, @RequestBody UserAddress input) {
        UserAddress a = addresses.findById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy địa chỉ"));
        if (!a.getUserId().equals(current.get().getId()))
            throw ErrorUtil.forbidden();
        a.setRecipientName(addressField(input.getRecipientName(), 150, true));
        String phone = PhoneNumbers.normalize(input.getRecipientPhone());
        if (phone == null)
            throw ErrorUtil.bad("Thiếu số điện thoại nhận hàng");
        a.setRecipientPhone(phone);
        a.setProvince(addressField(input.getProvince(), 120, true));
        a.setDistrict(addressField(input.getDistrict(), 120, false));
        a.setWard(addressField(input.getWard(), 120, false));
        a.setAddressLine(addressField(input.getAddressLine(), 300, true));
        // Owner and default flag cannot be changed by this form; past order address snapshots remain unchanged.
        return addresses.save(a);
    }

    private static String addressField(String value, int max, boolean required) {
        String clean = value == null ? "" : value.strip();
        if ((required && clean.isBlank()) || clean.length() > max)
            throw ErrorUtil.bad("Thông tin địa chỉ không hợp lệ");
        return clean.isBlank() ? null : clean;
    }

    @DeleteMapping("/addresses/{id}")
    @Transactional
    public void del(@PathVariable Long id) {
        UserAddress a = addresses.findById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy địa chỉ"));
        if (!a.getUserId().equals(current.get().getId()))
            throw ErrorUtil.forbidden();
        addresses.delete(a);
    }
    public record ChangePassword(String currentPassword, String newPassword) {}

    @PutMapping("/me/password")
    @Transactional
    public Object changePassword(@RequestBody ChangePassword f) {
        User u = current.get();
        if (f.currentPassword() == null || !encoder.matches(f.currentPassword(), u.getPasswordHash()))
            throw ErrorUtil.bad("Mật khẩu hiện tại không đúng");
        if (f.newPassword() == null || f.newPassword().length() < 8 || f.newPassword().length() > 72)
            throw ErrorUtil.bad("Mật khẩu mới từ 8 đến 72 ký tự");
        u.setPasswordHash(encoder.encode(f.newPassword()));
        u.setTokenVersion((u.getTokenVersion() == null ? 0 : u.getTokenVersion()) + 1);
        u.setUpdatedAt(java.time.LocalDateTime.now());
        repo.save(u);
        return Map.of("message", "Đã đổi mật khẩu. Vui lòng đăng nhập lại.");
    }
}
