package vn.edu.iuh.musicstore.service;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.repository.UserRepository;

@Service
public class CurrentUser {
    private final UserRepository repo;
    public CurrentUser(UserRepository repo) {
        this.repo = repo;
    }

    public User get() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth instanceof AnonymousAuthenticationToken || !auth.isAuthenticated())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Vui lòng đăng nhập");
        return repo.findByUsername(auth.getName()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
            "Tài khoản không tồn tại"));
    }

    public User optional() {
        try {
            return get();
        } catch (ResponseStatusException ex) {
            return null;
        }
    }

    public boolean staff() {
        User u = get();
        return java.util.Set.of("ADMIN", "STAFF", "STAFF_LEADER").contains(u.getRole());
    }
}
