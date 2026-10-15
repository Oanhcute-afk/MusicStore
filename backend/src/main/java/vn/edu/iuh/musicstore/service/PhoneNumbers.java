package vn.edu.iuh.musicstore.service;

import java.util.Objects;
import vn.edu.iuh.musicstore.repository.UserRepository;

public final class PhoneNumbers {
    private PhoneNumbers() {}

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank())
            return null;
        String p = raw.trim();
        if (!p.matches("^(?:0[35789][0-9]{8}|\\+84[35789][0-9]{8})$"))
            throw ErrorUtil.bad("Số điện thoại không hợp lệ");
        return p.startsWith("+84") ? "0" + p.substring(3) : p;
    }

    public static String unique(UserRepository repo, String raw, Long except) {
        String p = normalize(raw);
        if (p != null && repo.findByPhoneIn(java.util.List.of(p, "+84" + p.substring(1))).stream()
            .anyMatch(u -> !Objects.equals(u.getId(), except)))
            throw ErrorUtil.bad("SĐT đã được sử dụng");
        return p;
    }
}
